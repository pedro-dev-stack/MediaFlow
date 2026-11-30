package com.mediaflow

import android.app.Application
import com.mediaflow.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class MediaFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Evita iniciar o Koin duas vezes (ex.: processo reaproveitado / testes)
        if (GlobalContext.getOrNull() != null) return
        startKoin {
            androidLogger(Level.ERROR)
            androidContext(this@MediaFlowApplication)
            modules(appModule)
        }
    }
}