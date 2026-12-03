package com.exammate.ui.importfiles

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.exammate.data.repository.ExamRepository
import com.exammate.ocr.PdfPageRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ImportViewModel(
    private val repository: ExamRepository,
    private val context: Context
) : ViewModel() {

    // Official exam timetable: either one PDF or multiple images.
    private val _pdfUri = MutableStateFlow<Uri?>(null)
    val pdfUri: StateFlow<Uri?> = _pdfUri

    private val _examImageUris = MutableStateFlow<List<Uri>>(emptyList())
    val examImageUris: StateFlow<List<Uri>> = _examImageUris

    private val _examImageNames = MutableStateFlow<List<String>>(emptyList())
    val examImageNames: StateFlow<List<String>> = _examImageNames

    private val _imageUris = MutableStateFlow<List<Uri>>(emptyList())
    val imageUris: StateFlow<List<Uri>> = _imageUris

    private val _pdfName = MutableStateFlow("")
    val pdfName: StateFlow<String> = _pdfName

    private val _imageNames = MutableStateFlow<List<String>>(emptyList())
    val imageNames: StateFlow<List<String>> = _imageNames

    private val _pdfPageCount = MutableStateFlow(0)
    val pdfPageCount: StateFlow<Int> = _pdfPageCount

    private val _pdfError = MutableStateFlow<String?>(null)
    val pdfError: StateFlow<String?> = _pdfError

    private val _isCreating = MutableStateFlow(false)
    val isCreating: StateFlow<Boolean> = _isCreating

    private val _createdScheduleId = MutableStateFlow(0L)
    val createdScheduleId: StateFlow<Long> = _createdScheduleId

    private val _downloading = MutableStateFlow(false)
    val downloading: StateFlow<Boolean> = _downloading
    private val _downloadError = MutableStateFlow<String?>(null)
    val downloadError: StateFlow<String?> = _downloadError

    private val _notices = MutableStateFlow<List<UniversityTimetable.Notice>?>(null)
    internal val notices: StateFlow<List<UniversityTimetable.Notice>?> = _notices
    fun dismissNotices() { _notices.value = null }

    fun findUniversityTimetables() = universityRequest {
        _notices.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            UniversityTimetable.announcements()
        }
    }

    internal fun downloadUniversityTimetable(notice: UniversityTimetable.Notice) = universityRequest {
        dismissNotices()
        val (uri, title) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            UniversityTimetable.download(context, notice)
        }
        setPdfUri(uri)
        _pdfName.value = title
    }

    private fun universityRequest(action: suspend () -> Unit) {
        if (_downloading.value) return
        _downloading.value = true
        _downloadError.value = null
        viewModelScope.launch {
            try {
                action()
            } catch (e: java.util.concurrent.CancellationException) { throw e }
            catch (e: Exception) {
                _downloadError.value = "تعذر تحميل جدول الجامعة. " + (e.localizedMessage ?: "تحقق من الاتصال ثم أعد المحاولة.")
            } finally { _downloading.value = false }
        }
    }

    fun setPdfUri(uri: Uri) {
        _downloadError.value = null
        _pdfUri.value = uri
        _examImageUris.value = emptyList()
        _examImageNames.value = emptyList()
        _pdfName.value = getFileName(uri)
        val countResult = PdfPageRenderer.getPageCount(context, uri)
        countResult
            .onSuccess { count ->
                _pdfPageCount.value = count
                _pdfError.value = null
            }
            .onFailure { err ->
                _pdfPageCount.value = 0
                _pdfError.value = err.message ?: "تعذر قراءة ملف PDF"
            }
    }

    fun setExamImageUris(uris: List<Uri>) {
        _downloadError.value = null
        _pdfUri.value = null
        _pdfName.value = ""
        _pdfPageCount.value = 0
        _pdfError.value = null
        _examImageUris.value = uris
        _examImageNames.value = uris.map { getFileName(it) }
    }

    fun setImageUris(uris: List<Uri>) {
        _imageUris.value = uris
        _imageNames.value = uris.map { getFileName(it) }
    }

    fun createScheduleAndStartAnalysis() {
        val pdf = _pdfUri.value
        val examImages = _examImageUris.value
        val courseImages = _imageUris.value
        if ((pdf == null && examImages.isEmpty()) || courseImages.isEmpty()) return

        viewModelScope.launch {
            _isCreating.value = true
            try {
                val scheduleId = repository.createSchedule(
                    name = "جدول الاختبارات",
                    pdfName = if (pdf != null) _pdfName.value else _examImageNames.value.joinToString(", "),
                    imageName = _imageNames.value.joinToString(", "),
                    pageCount = if (pdf != null) _pdfPageCount.value else examImages.size
                )
                val prefs = context.getSharedPreferences("exam_mate_temp", Context.MODE_PRIVATE)
                prefs.edit().apply {
                    if (pdf != null) putString("exam_pdf_uri_$scheduleId", pdf.toString())
                    else remove("exam_pdf_uri_$scheduleId")
                    putString("exam_image_uris_ordered_$scheduleId", examImages.joinToString("\n") { it.toString() })
                    putString("image_uris_ordered_$scheduleId", courseImages.joinToString("\n") { it.toString() })
                }.apply()

                _createdScheduleId.value = scheduleId
            } finally {
                _isCreating.value = false
            }
        }
    }

    private fun getFileName(uri: Uri): String {
        val cursor = runCatching {
            context.contentResolver.query(uri, null, null, null, null)
        }.getOrNull()
        return cursor?.use {
            val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && nameIndex >= 0) {
                it.getString(nameIndex) ?: "ملف"
            } else "ملف"
        } ?: "ملف"
    }

    class Factory(
        private val repository: ExamRepository,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ImportViewModel(repository, context) as T
        }
    }
}
