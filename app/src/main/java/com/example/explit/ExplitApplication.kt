package com.example.explit

import android.app.Application
import com.example.explit.di.AppContainer

class ExplitApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer()
    }
}