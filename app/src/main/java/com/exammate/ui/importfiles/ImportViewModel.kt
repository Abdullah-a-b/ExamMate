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

    private val _pdfUri = MutableStateFlow<Uri?>(null)
    val pdfUri: StateFlow<Uri?> = _pdfUri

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

    fun setPdfUri(uri: Uri) {
        _pdfUri.value = uri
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

    fun setImageUris(uris: List<Uri>) {
        _imageUris.value = uris
        _imageNames.value = uris.map { getFileName(it) }
    }

    fun createScheduleAndStartAnalysis() {
        val pdf = _pdfUri.value ?: return
        val images = _imageUris.value
        if (images.isEmpty()) return

        viewModelScope.launch {
            _isCreating.value = true
            try {
                val scheduleId = repository.createSchedule(
                    name = "جدول الاختبارات",
                    pdfName = _pdfName.value,
                    imageName = _imageNames.value.joinToString(", "),
                    pageCount = _pdfPageCount.value
                )
                val prefs = context.getSharedPreferences("exam_mate_temp", Context.MODE_PRIVATE)
                prefs.edit()
                    .putString("pdf_uri_$scheduleId", pdf.toString())
                    .putStringSet("image_uris_$scheduleId", images.map { it.toString() }.toSet())
                    .apply()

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
