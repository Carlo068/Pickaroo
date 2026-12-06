package com.example.pikaroo.common.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object CustomerOrderNotificationScheduler {
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CustomerOrderNotificationWorker.UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest(),
        )
    }

    fun syncNow(context: Context) {
        WorkManager.getInstance(context).enqueue(oneTimeRequest())
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(CustomerOrderNotificationWorker.UNIQUE_PERIODIC_WORK)
    }

    internal fun periodicRequest(): PeriodicWorkRequest = PeriodicWorkRequestBuilder<CustomerOrderNotificationWorker>(PERIODIC_INTERVAL_MINUTES, TimeUnit.MINUTES)
        .setConstraints(networkConstraint())
        .build()

    internal fun oneTimeRequest(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<CustomerOrderNotificationWorker>()
        .setConstraints(networkConstraint())
        .build()

    private fun networkConstraint() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    const val PERIODIC_INTERVAL_MINUTES = 15L
}
