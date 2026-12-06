package com.example.pikaroo.common.notifications

import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class CustomerOrderNotificationSchedulerTest {
    @Test fun `periodic work is unique network constrained and respects the platform minimum`() {
        val request = CustomerOrderNotificationScheduler.periodicRequest()
        assertEquals("customer_order_status_notifications", CustomerOrderNotificationWorker.UNIQUE_PERIODIC_WORK)
        assertTrue(request.workSpec.isPeriodic)
        assertEquals(TimeUnit.MINUTES.toMillis(CustomerOrderNotificationScheduler.PERIODIC_INTERVAL_MINUTES), request.workSpec.intervalDuration)
        assertEquals(NetworkType.CONNECTED, request.workSpec.constraints.requiredNetworkType)
        assertEquals(CustomerOrderNotificationWorker::class.java.name, request.workSpec.workerClassName)
    }

    @Test fun `foreground sync is one time and also requires a network`() {
        val request = CustomerOrderNotificationScheduler.oneTimeRequest()
        assertEquals(NetworkType.CONNECTED, request.workSpec.constraints.requiredNetworkType)
        assertEquals(CustomerOrderNotificationWorker::class.java.name, request.workSpec.workerClassName)
        assertTrue(!request.workSpec.isPeriodic)
    }
}
