package com.mskaraoglu.passwordvault

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.WorkManager
import com.mskaraoglu.passwordvault.worker.TrashCleanupWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application sınıfı.
 * Hilt DI, özel HiltWorkerFactory yapılandırması ve günlük çöp kutusu temizliği başlatılır.
 */
@HiltAndroidApp
class PasswordVaultApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // 30 günlük otomatik çöp kutusu temizliğini planla
        TrashCleanupWorker.schedule(WorkManager.getInstance(this))
    }
}
