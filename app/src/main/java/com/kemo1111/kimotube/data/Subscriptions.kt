package com.kemo1111.kimotube.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class Subscription(
    val channelId: String,
    val name: String,
    val avatarUrl: String?,
    val url: String,
)

/**
 * Subscriptions kept on the device. KimoTube has no YouTube sign-in, so following a channel
 * is a local choice rather than a YouTube subscription.
 */
object Subscriptions {

    private const val FILE = "kimotube_subscriptions"
    private const val KEY = "channels"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    fun all(): List<Subscription> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        Subscription(
                            channelId = id,
                            name = item.optString("name"),
                            avatarUrl = item.optString("avatar").takeIf { it.isNotBlank() },
                            url = item.optString("url"),
                        )
                    )
                }
            }
        } catch (failure: Throwable) {
            emptyList()
        }
    }

    fun isSubscribed(channelId: String): Boolean = all().any { it.channelId == channelId }

    /** Returns true when the channel ends up subscribed. */
    fun toggle(subscription: Subscription): Boolean {
        val current = all()
        val without = current.filterNot { it.channelId == subscription.channelId }
        val nowSubscribed = without.size == current.size
        save(if (nowSubscribed) without + subscription else without)
        return nowSubscribed
    }

    fun remove(channelId: String) {
        save(all().filterNot { it.channelId == channelId })
    }

    private fun save(items: List<Subscription>) {
        if (!::prefs.isInitialized) return
        val array = JSONArray()
        items.forEach { subscription ->
            array.put(
                JSONObject()
                    .put("id", subscription.channelId)
                    .put("name", subscription.name)
                    .put("avatar", subscription.avatarUrl.orEmpty())
                    .put("url", subscription.url)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }
}
