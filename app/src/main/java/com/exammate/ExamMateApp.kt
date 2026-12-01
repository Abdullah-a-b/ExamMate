package com.exammate

import android.app.Application
import com.exammate.data.local.ExamMateDatabase
import com.exammate.data.repository.ExamRepository
import com.exammate.data.repository.SettingsRepository

class ExamMateApp : Application() {

    val database by lazy {
        ExamMateDatabase.getInstance(this)
    }

    val repository by lazy {
        ExamRepository(database.examMateDao())
    }

    val settingsRepository by lazy {
        SettingsRepository(this)
    }
}
