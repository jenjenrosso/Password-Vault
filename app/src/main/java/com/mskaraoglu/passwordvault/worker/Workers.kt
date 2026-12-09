package com.mskaraoglu.passwordvault.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.mskaraoglu.passwordvault.domain.usecase.CleanupTrashUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Çöp kutusu temizleme Worker'ı.
 * 30 günü geçmiş öğeleri otomatik olarak kalıcı siler.
 * Günde bir kez çalışır.
 */
@HiltWorker
class TrashCleanupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val cleanupTrashUseCase: CleanupTrashUseCase
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val WORK_NAME = "trash_cleanup_work"

        fun schedule(workManager: WorkManager) {
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<TrashCleanupWorker>(
                repeatInterval = 1,
                repeatIntervalTimeUnit = TimeUnit.DAYS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        return try {
            val cleaned = cleanupTrashUseCase()
            Result.success(
                workDataOf("cleaned_count" to (cleaned.getOrNull() ?: 0))
            )
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

/**
 * Şifre değiştirme hatırlatıcı Worker'ı.
 * Belirli gün sayısı geçen şifreler için bildirim gönderir.
 */
@HiltWorker
class PasswordReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val WORK_NAME = "password_reminder_work"
        const val KEY_PLATFORM_ID = "platform_id"
        const val KEY_PLATFORM_NAME = "platform_name"
        const val KEY_DAYS = "days"

        fun scheduleForPlatform(
            workManager: WorkManager,
            platformId: Long,
            platformName: String,
            daysDelay: Int
        ) {
            val data = workDataOf(
                KEY_PLATFORM_ID to platformId,
                KEY_PLATFORM_NAME to platformName,
                KEY_DAYS to daysDelay
            )

            val request = OneTimeWorkRequestBuilder<PasswordReminderWorker>()
                .setInitialDelay(daysDelay.toLong(), TimeUnit.DAYS)
                .setInputData(data)
                .build()

            workManager.enqueueUniqueWork(
                "$WORK_NAME-$platformId",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        val platformName = inputData.getString(KEY_PLATFORM_NAME) ?: return Result.failure()
        val days = inputData.getInt(KEY_DAYS, 90)

        sendReminderNotification(platformName, days)

        return Result.success()
    }

    private fun sendReminderNotification(platformName: String, days: Int) {
        val notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        val channelId = "password_reminder"

        // Bildirim kanalı oluştur (API 26+)
        val channel = android.app.NotificationChannel(
            channelId,
            "Şifre Hatırlatıcıları",
            android.app.NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Şifre değiştirme hatırlatmaları"
        }
        notificationManager.createNotificationChannel(channel)

        val notification = androidx.core.app.NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Şifre Değiştirme Hatırlatıcısı")
            .setContentText("$platformName için şifrenizi değiştirmeniz öneriliyor ($days gün geçti)")
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(platformName.hashCode(), notification)
    }
}
