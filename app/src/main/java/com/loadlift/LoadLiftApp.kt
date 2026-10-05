package com.loadlift

import android.app.Application

class LoadLiftApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Phase 1: the encrypted DB is created lazily on first DatabaseProvider.get().
    }
}
