package com.example.pikaroo.ui.orders.view

import androidx.compose.runtime.Composable
import com.example.pikaroo.common.formatting.localizedDateTime
import java.util.Locale

/** Formats server timestamps with the selected app language and the device's local time zone. */
@Composable
fun formatTime(iso: String?): String? = localizedDateTime(iso)

/** Pure overload for focused formatting tests and non-Compose callers. */
fun formatTime(iso: String?, locale: Locale, timeZoneId: String? = null): String? =
    com.example.pikaroo.common.formatting.formatLocalizedDateTime(iso, locale, timeZoneId)
