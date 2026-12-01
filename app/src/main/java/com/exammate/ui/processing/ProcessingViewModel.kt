package com.exammate.ui.processing

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.exammate.data.repository.ExamRepository
import com.exammate.data.repository.SettingsRepository
import com.exammate.domain.matcher.ExamMatcher
import com.exammate.domain.model.Course
import com.exammate.domain.model.ExamSlot
import com.exammate.domain.parser.CourseParser
import com.exammate.domain.parser.ExamScheduleParser
import com.exammate.ocr.PdfPageRenderer
import com.exammate.ocr.TesseractEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProcessingViewModel(
    private val repository: ExamRepository,
    private val settingsRepository: SettingsRepository,
    private val context: Context,
    private val scheduleId: Long
) : ViewModel() {

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage

    private val _totalPages = MutableStateFlow(0)
    val totalPages: StateFlow<Int> = _totalPages

    private val _statusMessage = MutableStateFlow("جاري التجهيز...")
    val statusMessage: StateFlow<String> = _statusMessage

    private val _isComplete = MutableStateFlow(false)
    val isComplete: StateFlow<Boolean> = _isComplete

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _ocrWarning = MutableStateFlow<String?>(null)
    val ocrWarning: StateFlow<String?> = _ocrWarning

    private val tesseractEngine = TesseractEngine(context)
    private var processingJob: Job? = null

    fun startProcessing() {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            try {
                _error.value = null
                _ocrWarning.value = null
                _progress.value = 0f

                val prefs = context.getSharedPreferences("exam_mate_temp", Context.MODE_PRIVATE)
                val pdfUriStr = prefs.getString("pdf_uri_$scheduleId", null)
                val imageUriStrs = prefs.getStringSet("image_uris_$scheduleId", emptySet()).orEmpty()

                if (pdfUriStr == null || imageUriStrs.isEmpty()) {
                    _error.value = "لم يتم العثور على الملفات المحددة"
                    return@launch
                }

                val availability = withContext(Dispatchers.IO) { tesseractEngine.checkAvailability() }
                if (!availability.isReady) {
                    _ocrWarning.value = "تنبيه: ملفات اللغة المحلية (ara.traineddata / eng.traineddata) غير مثبتة. سيتم فتح شاشة المراجعة لإدخال المواد أو تعديلها يدوياً."
                }

                val inPersonDuration = settingsRepository.inPersonDuration.first()
                val blendedDuration = settingsRepository.blendedDuration.first()
                val customExclusions = settingsRepository.excludedSubjects.first().toList()

                _statusMessage.value = "قراءة صور جدول المواد المسجلة..."
                _progress.value = 0.1f
                val courses = processCoursesImages(
                    imageUris = imageUriStrs.map { Uri.parse(it) },
                    inPersonDuration = inPersonDuration,
                    blendedDuration = blendedDuration,
                    customExclusions = customExclusions
                )

                if (!isActive) return@launch

                _statusMessage.value = "قراءة صفحات جدول الاختبارات (PDF)..."
                _progress.value = 0.25f
                val pdfResult = processPdfExamSchedule(Uri.parse(pdfUriStr))
                if (pdfResult.isFailure) {
                    _error.value = pdfResult.exceptionOrNull()?.message ?: "تعذر قراءة ملف PDF"
                    return@launch
                }
                val examSlots = pdfResult.getOrDefault(emptyList())

                if (!isActive) return@launch

                _statusMessage.value = "حفظ البيانات ومطابقة الاختبارات..."
                _progress.value = 0.85f
                repository.saveCourses(courses, scheduleId)
                repository.saveExamSlots(examSlots, scheduleId)

                val matchResults = ExamMatcher.matchAll(
                    courses = courses,
                    examSlots = examSlots,
                    customExclusions = customExclusions,
                    inPersonDuration = inPersonDuration,
                    blendedDuration = blendedDuration
                )
                repository.saveExams(matchResults.map { it.exam }, scheduleId)

                _statusMessage.value = "اكتمل التحليل"
                _progress.value = 1f
                _isComplete.value = true
            } catch (e: Exception) {
                if (isActive) {
                    _error.value = "حدث خطأ أثناء المعالجة: ${e.localizedMessage}"
                }
            }
        }
    }

    fun cancelProcessing() {
        processingJob?.cancel()
    }

    private suspend fun processCoursesImages(
        imageUris: List<Uri>,
        inPersonDuration: Int,
        blendedDuration: Int,
        customExclusions: List<String>
    ): List<Course> = withContext(Dispatchers.IO) {
        val allCourses = mutableListOf<Course>()
        imageUris.forEachIndexed { idx, uri ->
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull() ?: return@forEachIndexed

            try {
                val ocrResult = tesseractEngine.recognizeWithBoxes(bitmap, detectSeparators = false)
                val pageResult = ocrResult.getOrNull()
                if (pageResult != null) {
                    val parsed = CourseParser.parseFromOcrResult(
                        ocr = pageResult,
                        inPersonDuration = inPersonDuration,
                        blendedDuration = blendedDuration,
                        customExclusions = customExclusions,
                        sourceImageId = (idx + 1).toLong()
                    )
                    allCourses.addAll(parsed)
                }
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
        allCourses
    }

    private suspend fun processPdfExamSchedule(pdfUri: Uri): Result<List<ExamSlot>> =
        withContext(Dispatchers.IO) {
            val allSlots = mutableListOf<ExamSlot>()
            val renderResult = PdfPageRenderer.renderPagesSequentially(
                context = context,
                uri = pdfUri,
                scale = 2
            ) { pageNum, total, bitmap ->
                _currentPage.value = pageNum
                _totalPages.value = total
                _statusMessage.value = "معالجة الصفحة $pageNum من $total..."
                _progress.value = 0.25f + (0.55f * pageNum / total.coerceAtLeast(1))

                val pageResult = tesseractEngine.recognizeWithBoxes(bitmap, detectSeparators = true).getOrNull()
                if (pageResult != null) {
                    allSlots.addAll(ExamScheduleParser.parseExamPage(pageResult, pageNum))
                }
            }

            if (renderResult.isFailure) {
                Result.failure(renderResult.exceptionOrNull() ?: Exception("فشل قراءة PDF"))
            } else {
                Result.success(allSlots)
            }
        }

    class Factory(
        private val repository: ExamRepository,
        private val settingsRepository: SettingsRepository,
        private val context: Context,
        private val scheduleId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProcessingViewModel(repository, settingsRepository, context, scheduleId) as T
        }
    }
}
