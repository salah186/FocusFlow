package com.example.focusflow

import android.app.Application
import com.example.focusflow.data.local.FocusFlowDatabase
import com.example.focusflow.data.local.PreferencesManager
import com.example.focusflow.data.repository.FocusFlowRepository
import com.example.focusflow.timer.FocusTimerCoordinator

class FocusFlowApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(application: Application) {
    val database: FocusFlowDatabase = FocusFlowDatabase.build(application)
    val preferencesManager: PreferencesManager = PreferencesManager(application)
    val repository: FocusFlowRepository = FocusFlowRepository(database, preferencesManager)
    val timerCoordinator: FocusTimerCoordinator = FocusTimerCoordinator(
        context = application,
        preferencesManager = preferencesManager,
        repository = repository
    )
}
