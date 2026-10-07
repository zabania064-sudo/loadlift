package com.loadlift

import android.app.Application
import android.content.Intent
import android.os.Process
import android.util.Log
import com.loadlift.ui.CrashReportActivity
import kotlin.system.exitProcess

class LoadLiftApp : Application() {
    override fun onCreate() {
        super.onCreate()
        installCrashReporter()
        // Phase 1: the encrypted DB is created lazily on first DatabaseProvider.get().
    }

    /**
     * Last-resort: on any uncaught exception, persist the stack trace and
     * open CrashReportActivity in the :crash process (which survives this
     * process dying) instead of the generic "keeps stopping" dialog.
     */
    private fun installCrashReporter() {
        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            try {
                val trace = Log.getStackTraceString(e)
                try {
                    openFileOutput("crash.log", MODE_PRIVATE).use {
                        it.write(trace.toByteArray())
                    }
                } catch (_: Exception) {
                }
                val i = Intent(this, CrashReportActivity::class.java).apply {
                    putExtra(CrashReportActivity.EXTRA_TRACE, trace)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(i)
            } catch (_: Exception) {
            }
            Process.killProcess(Process.myPid())
            exitProcess(1)
        }
    }
}
