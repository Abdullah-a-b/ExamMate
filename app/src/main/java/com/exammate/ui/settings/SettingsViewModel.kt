package com.exammate.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.exammate.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

    val inPersonDuration: StateFlow<Int> = settingsRepository.inPersonDuration
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 75)

    val blendedDuration: StateFlow<Int> = settingsRepository.blendedDuration
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 50)

    val excludedSubjects: StateFlow<Set<String>> = settingsRepository.excludedSubjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsRepository.DEFAULT_EXCLUDED_SUBJECTS)

    fun setInPersonDuration(minutes: Int) {
        viewModelScope.launch { settingsRepository.setInPersonDuration(minutes) }
    }

    fun setBlendedDuration(minutes: Int) {
        viewModelScope.launch { settingsRepository.setBlendedDuration(minutes) }
    }

    fun addExcludedSubject(subject: String) {
        viewModelScope.launch { settingsRepository.addExcludedSubject(subject) }
    }

    fun removeExcludedSubject(subject: String) {
        viewModelScope.launch { settingsRepository.removeExcludedSubject(subject) }
    }

    class Factory(private val settingsRepository: SettingsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository) as T
        }
    }
}
