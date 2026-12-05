package com.nestscout.a2ui.android.app

import android.app.Application

class NestScoutApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(applicationContext = this)
    }
}
