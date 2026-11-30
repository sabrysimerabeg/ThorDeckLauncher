package com.thordeck

import android.app.Application

class DeckApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        AppState.manual.value = Prefs.manual
    }
}
