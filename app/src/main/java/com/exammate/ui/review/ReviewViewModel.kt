package com.exammate.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.exammate.data.repository.ExamRepository
import com.exammate.domain.model.Exam
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReviewViewModel(
    private val repository: ExamRepository,
    private val scheduleId: Long
) : ViewModel() {

    private val edits = kotlinx.coroutines.flow.MutableStateFlow<Map<Long, Exam>>(emptyMap())
    val exams = kotlinx.coroutines.flow.combine(repository.getExams(scheduleId), edits) { rows, changes ->
        rows.map { changes[it.id] ?: it }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateExam(exam: Exam) { edits.value = edits.value + (exam.id to exam) }

    private var leaving = false
    fun finish(confirm: Boolean, navigate: () -> Unit) {
        if (leaving) return
        leaving = true
        viewModelScope.launch {
            try {
                if (confirm) repository.confirmReview(scheduleId, edits.value.values.toList())
                else repository.discardDraft(scheduleId)
                navigate()
            } finally { leaving = false }
        }
    }

    class Factory(
        private val repository: ExamRepository,
        private val scheduleId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReviewViewModel(repository, scheduleId) as T
        }
    }
}
