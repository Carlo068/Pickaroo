package com.example.pikaroo.common.notifications

import com.example.pikaroo.common.preferences.DurableStringStore
import com.example.pikaroo.common.preferences.StringStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.security.MessageDigest

/** Device-local read markers, partitioned by the authenticated account. */
class OrderNotificationReadStore(private val store: StringStore) {
    private val gson = Gson()
    private val stringListType = object : TypeToken<List<String>>() {}.type

    fun read(accountId: String): Set<String> {
        if (accountId.isBlank()) return emptySet()
        val saved = store.get(key(accountId)) ?: return emptySet()
        return runCatching { gson.fromJson<List<String>>(saved, stringListType)?.toSet().orEmpty() }
            .getOrDefault(emptySet())
    }

    fun markRead(accountId: String, notificationId: String): Set<String> {
        if (accountId.isBlank() || notificationId.isBlank()) return read(accountId)
        val updated = (read(accountId) + notificationId).toList().takeLast(MAX_SAVED_READ_IDS).toSet()
        val value = gson.toJson(updated)
        val storageKey = key(accountId)
        if (store is DurableStringStore) store.putDurably(storageKey, value) else store.put(storageKey, value)
        return updated
    }

    private fun key(accountId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(accountId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "order_notification_read_$digest"
    }

    private companion object { const val MAX_SAVED_READ_IDS = 500 }
}
