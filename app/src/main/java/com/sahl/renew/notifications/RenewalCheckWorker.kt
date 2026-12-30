package com.sahl.renew.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sahl.renew.data.local.SahlRenewDatabase
import com.sahl.renew.data.repository.RenewalRepository
import com.sahl.renew.domain.logic.RenewalCalculator
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class RenewalCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val db = SahlRenewDatabase.getInstance(applicationContext)
            val repository = RenewalRepository(db)
            val today = LocalDate.now()

            val activeItems = repository.getActiveItemsOnce()
            activeItems.forEach { item ->
                val offset = RenewalCalculator.matchingReminderOffset(item, today)
                if (offset != null) {
                    if (!ReminderNotifier.wasAlreadyNotifiedToday(applicationContext, item.id, item.dueDateIso, offset, today)) {
                        ReminderNotifier.showReminder(applicationContext, item, offset)
                        ReminderNotifier.markNotifiedToday(applicationContext, item.id, item.dueDateIso, offset, today)
                    }
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "sahl_renew_daily_check"
        private const val IMMEDIATE_WORK_NAME = "sahl_renew_immediate_check"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<RenewalCheckWorker>(12, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<RenewalCheckWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
