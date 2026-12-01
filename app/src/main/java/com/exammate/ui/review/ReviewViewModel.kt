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

    val exams: StateFlow<List<Exam>> = repository.getExams(scheduleId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateExam(exam: Exam) {
        viewModelScope.launch {
            repository.updateExam(exam, scheduleId)
        }
    }

    fun markScheduleComplete() {
        viewModelScope.launch {
            val schedule = repository.getSchedule(scheduleId)
            if (schedule != null) {
                repository.updateSchedule(
                    schedule.copy(
                        isComplete = true,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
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
