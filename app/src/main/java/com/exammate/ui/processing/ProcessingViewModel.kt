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
import com.exammate.ocr.readExamImage
import com.exammate.ocr.isUniversityCover
import com.exammate.ocr.readExamPage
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

    private val _tables = MutableStateFlow(0)
    val tables: StateFlow<Int> = _tables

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
                _tables.value = 0
                _currentPage.value = 0
                _totalPages.value = 0
                _progress.value = 0f

                val prefs = context.getSharedPreferences("exam_mate_temp", Context.MODE_PRIVATE)
                // Prefer the current ordered keys; keep compatibility with older saved schedules.
                val pdfUriStr = prefs.getString(
                    "exam_pdf_uri_$scheduleId",
                    prefs.getString("pdf_uri_$scheduleId", null)
                )
                val examImageUris = prefs.getString("exam_image_uris_ordered_$scheduleId", null)
                    ?.lineSequence()?.filter { it.isNotBlank() }?.toList()
                    ?: prefs.getStringSet("exam_image_uris_$scheduleId", emptySet()).orEmpty().toList()
                val courseImageUris = prefs.getString("image_uris_ordered_$scheduleId", null)
                    ?.lineSequence()?.filter { it.isNotBlank() }?.toList()
                    ?: prefs.getStringSet("image_uris_$scheduleId", emptySet()).orEmpty().toList()

                if ((pdfUriStr == null && examImageUris.isEmpty()) || courseImageUris.isEmpty()) {
                    _error.value = "لم يتم العثور على الملفات المحددة. ارجع إلى شاشة الاستيراد واختر جدول الاختبارات وصور المواد."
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
                val registrationReads = mutableListOf<String>()
                val courses = processCoursesImages(
                    reads = registrationReads,
                    imageUris = courseImageUris.map { Uri.parse(it) },
                    inPersonDuration = inPersonDuration,
                    blendedDuration = blendedDuration,
                    customExclusions = customExclusions
                )

                if (!isActive) return@launch

                _statusMessage.value = if (pdfUriStr != null) {
                    "قراءة صفحات جدول الاختبارات (PDF)..."
                } else {
                    "قراءة صور جدول الاختبارات..."
                }
                _progress.value = 0.25f
                val extractionIssues = mutableListOf<String>()
                val examResult = if (pdfUriStr != null) {
                    processPdfExamSchedule(Uri.parse(pdfUriStr), extractionIssues)
                } else {
                    processExamImages(examImageUris.map { Uri.parse(it) }, extractionIssues)
                }
                if (examResult.isFailure) {
                    _error.value = examResult.exceptionOrNull()?.message ?: "تعذر قراءة جدول الاختبارات"
                    return@launch
                }
                val examSlots = examResult.getOrDefault(emptyList())

                if (!isActive) return@launch

                _statusMessage.value = "حفظ البيانات ومطابقة الاختبارات..."
                _progress.value = 0.85f

                if (android.util.Log.isLoggable("ExamMateOCR", android.util.Log.DEBUG)) {
                    courses.forEach { android.util.Log.d("ExamMateOCR", "course ${it.courseCodeRaw} ${it.courseName} days=${it.days} mode=${it.deliveryMode} lecture=${it.lectureStart}-${it.lectureEndCalculated} excluded=${it.excluded}") }
                    examSlots.filter { it.tableType == com.exammate.domain.model.TableType.INDIRECT }.forEach {
                        android.util.Log.d("ExamMateOCR", "page=${it.timetablePage} days=${it.dayGroup} lecture=${it.lectureStart}-${it.lectureEnd} exam=${it.examDate} ${it.examStart}-${it.examEnd}")
                    }
                }
                val matchResults = ExamMatcher.matchAll(
                    courses = courses.mapIndexed { i, course -> course.copy(id = i + 1L) },
                    examSlots = examSlots.mapIndexed { i, slot -> slot.copy(id = i + 1L) },
                    customExclusions = customExclusions,
                    inPersonDuration = inPersonDuration,
                    blendedDuration = blendedDuration
                )
                if (android.util.Log.isLoggable("ExamMateOCR", android.util.Log.DEBUG))
                    matchResults.forEach { android.util.Log.d("ExamMateOCR", "${it.exam.courseCode} ${it.status} ${it.reason}") }
                val issueSummary = extractionIssues.takeIf { it.isNotEmpty() }?.let {
                    "استخراج غير مكتمل (${it.size}). " + it.take(3).joinToString("، ")
                }
                if (examSlots.isEmpty() || (issueSummary != null && repository.getCoursesSync(scheduleId).isNotEmpty())) {
                    _error.value = issueSummary ?: "تعذر استخراج أي صف من جدول الامتحانات"
                    return@launch
                }
                val exams = matchResults.map { result ->
                    if (issueSummary == null) result.exam else result.exam.copy(
                        matchStatus = com.exammate.domain.model.MatchStatus.NEEDS_REVIEW,
                        notes = issueSummary + " — " + result.reason
                    )
                }
                repository.saveImport(scheduleId, courses, examSlots, exams)

                val indirect = examSlots.count { it.tableType == com.exammate.domain.model.TableType.INDIRECT }
                val source = if (pdfUriStr != null) "صفحات PDF" else "صور"
                prefs.edit().putString("import_report_$scheduleId",
                    "$source: ${_totalPages.value} • جداول مصوّرة: ${_tables.value}\nصفوف مستخرجة: ${examSlots.size} • منها فترات محاضرات: $indirect" +
                    registrationReads.joinToString("\n", prefix="\n") + (issueSummary?.let { "\n$it" } ?: "")).apply()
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

    fun discard(navigate: () -> Unit) {
        cancelProcessing()
        viewModelScope.launch {
            repository.discardDraft(scheduleId)
            navigate()
        }
    }

    fun cancelProcessing() {
        processingJob?.cancel()
    }

    private suspend fun processCoursesImages(
        imageUris: List<Uri>,
        reads: MutableList<String>,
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
            }.getOrNull() ?: error("تعذر فتح صورة المواد رقم ${idx + 1}")

            try {
                val ocrResult = tesseractEngine.recognizeRegistration(bitmap)
                val pageResult = ocrResult.getOrThrow()
                val parsed = CourseParser.parseFromOcrResult(
                    ocr = pageResult,
                    inPersonDuration = inPersonDuration,
                    blendedDuration = blendedDuration,
                    customExclusions = customExclusions,
                    sourceImageId = (idx + 1).toLong()
                )
                check(parsed.isNotEmpty()) { "تعذر استخراج المواد من الصورة رقم ${idx + 1}" }
                val method = if (pageResult.tableRows.isEmpty()) "قراءة نصية" else "قراءة خلايا"
                reads += "صورة التسجيل ${idx+1}: $method، ${bitmap.width}×${bitmap.height}"
                allCourses.addAll(parsed)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
        allCourses
    }


    private suspend fun processExamImages(imageUris: List<Uri>, issues: MutableList<String>): Result<List<ExamSlot>> =
        withContext(Dispatchers.IO) {
            val allSlots = mutableListOf<ExamSlot>()
            try {
                imageUris.forEachIndexed { index, uri ->
                    if (!isActive) return@withContext Result.failure(Exception("تم إلغاء المعالجة"))

                    _currentPage.value = index + 1
                    _totalPages.value = imageUris.size
                    _statusMessage.value = "معالجة صورة جدول الاختبارات ${index + 1} من ${imageUris.size}..."
                    _progress.value = 0.25f + (0.55f * (index + 1) / imageUris.size.coerceAtLeast(1))

                    val result = tesseractEngine.readExamImage(context,uri,index+1)
                    _tables.value += result.tables
                    allSlots += result.slots
                    issues += result.issues
                }
                Result.success(allSlots)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun processPdfExamSchedule(pdfUri: Uri, issues: MutableList<String>): Result<List<ExamSlot>> =
        withContext(Dispatchers.IO) {
            val allSlots = mutableListOf<ExamSlot>()
            var universityScan = false
            val renderResult = PdfPageRenderer.renderPagesSequentially(
                context = context,
                uri = pdfUri,
                scale = 2
            ) { pageNum, total, bitmap ->
                _currentPage.value = pageNum
                _totalPages.value = total
                _statusMessage.value = "معالجة صفحة PDF رقم $pageNum من $total..."
                _progress.value = 0.25f + (0.55f * pageNum / total.coerceAtLeast(1))

                if (pageNum == 1) {
                    universityScan = tesseractEngine.isUniversityCover(bitmap)
                    if (universityScan) return@renderPagesSequentially
                }
                tesseractEngine.readExamPage(bitmap, pageNum, universityScan).let { result ->
                    _tables.value += result.tables
                    allSlots += result.slots
                    issues += result.issues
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
