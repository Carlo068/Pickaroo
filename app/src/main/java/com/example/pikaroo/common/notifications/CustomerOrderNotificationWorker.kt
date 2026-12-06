package com.example.pikaroo.common.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.preferences.KeystoreStringStore
import com.example.pikaroo.ui.auth.model.RoleMode
import kotlinx.coroutines.CancellationException

class CustomerOrderNotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer()
        val session = container.sessionRepository
        if (session.session()?.biometricGated == true) return Result.success()
        val accountId = session.userId()
        if (accountId.isBlank() || session.roles().none { RoleMode.of(it.role) == RoleMode.CUSTOMER }) return Result.success()

        return try {
            val publisher = OrderNotificationPublisher(applicationContext)
            OrderNotificationSyncEngine(
                repository = container.orderNotificationRepository,
                checkpoints = OrderNotificationCheckpointStore(KeystoreStringStore(applicationContext)),
                publish = publisher::publish,
            ).sync(accountId)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "customer_order_status_notifications"
    }
}
