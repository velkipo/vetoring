package dev.velkipo.vetoring

import android.app.Application
import dev.velkipo.vetoring.core.logging.DebugLogger
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class VetoRingApp : Application() {

    @Inject
    lateinit var debugLogger: DebugLogger

    override fun onCreate() {
        super.onCreate()

        if (debugLogger.isEnabled()) {
            debugLogger.log("VetoRingApp", "Process started (debug logging active)")
        }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                debugLogger.log("FATAL", "Uncaught exception on thread '${thread.name}'", throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
