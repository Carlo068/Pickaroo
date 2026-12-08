package com.example.pikaroo

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.pikaroo.ui.navigation.AppNavigation
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLink
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLinkParser
import com.example.pikaroo.ui.auth.data.EmailVerificationLink
import com.example.pikaroo.ui.auth.data.EmailVerificationLinkParser
import com.example.pikaroo.ui.theme.PikarooTheme

class MainActivity : AppCompatActivity() {
    private var notificationOrderId by mutableStateOf<String?>(null)
    private var notificationRequestId by mutableStateOf(0L)
    private var recoveryLink by mutableStateOf<PasswordRecoveryLink?>(null)
    private var recoveryRequestId by mutableStateOf(0L)
    private var verificationLink by mutableStateOf<EmailVerificationLink?>(null)
    private var verificationRequestId by mutableStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationOrderId = intent.getStringExtra(EXTRA_NOTIFICATION_ORDER_ID)
        notificationRequestId = android.os.SystemClock.uptimeMillis()
        // A recreated activity (rotation, process death) still holds the original launch intent;
        // re-reading its one-time link would redeem a consumed token again.
        if (savedInstanceState == null) {
            captureRecoveryLink(intent)
            captureVerificationLink(intent)
        }
        // The app draws behind the system bars on every Android version (Android 15+ forces it
        // anyway). Its screens are light, so the bar icons are dark; screens with an orange header
        // switch the status bar icons to light with LightStatusBarIcons().
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, DARK_SCRIM),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, DARK_SCRIM)
        )
        setContent {
            PikarooTheme(darkTheme = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AppNavigation(
                        initialOrderId = notificationOrderId,
                        notificationRequestId = notificationRequestId,
                        recoveryLink = recoveryLink,
                        recoveryRequestId = recoveryRequestId,
                        onRecoveryLinkHandled = { recoveryLink = null },
                        verificationLink = verificationLink,
                        verificationRequestId = verificationRequestId,
                        onVerificationLinkHandled = { verificationLink = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationOrderId = intent.getStringExtra(EXTRA_NOTIFICATION_ORDER_ID)
        notificationRequestId = android.os.SystemClock.uptimeMillis()
        captureRecoveryLink(intent)
        captureVerificationLink(intent)
    }

    private fun captureVerificationLink(intent: android.content.Intent) {
        val parsed = EmailVerificationLinkParser.parse(intent.data?.toString()) ?: return
        verificationLink = parsed
        verificationRequestId = android.os.SystemClock.uptimeMillis().coerceAtLeast(1L)
    }

    private fun captureRecoveryLink(intent: android.content.Intent) {
        val parsed = PasswordRecoveryLinkParser.parse(intent.data?.toString()) ?: return
        recoveryLink = parsed
        recoveryRequestId = android.os.SystemClock.uptimeMillis().coerceAtLeast(1L)
    }

    companion object {
        /** Behind the bars only where the system cannot draw dark icons (navigation bar below Android 8). */
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
        const val EXTRA_NOTIFICATION_ORDER_ID = "com.example.pikaroo.EXTRA_NOTIFICATION_ORDER_ID"
    }
}
