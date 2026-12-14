package com.kemo1111.kimotube.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class StoredVideo(
    val url: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationText: String?,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("url", url)
        .put("title", title)
        .put("channel", channelName)
        .put("thumb", thumbnailUrl.orEmpty())
        .put("duration", durationText.orEmpty())

    companion object {
        fun fromJson(json: JSONObject): StoredVideo? {
            val url = json.optString("url")
            if (url.isBlank()) return null
            return StoredVideo(
                url = url,
                title = json.optString("title"),
                channelName = json.optString("channel"),
                thumbnailUrl = json.optString("thumb").takeIf { it.isNotBlank() },
                durationText = json.optString("duration").takeIf { it.isNotBlank() },
            )
        }
    }
}

private object JsonPrefs {
    fun read(prefs: SharedPreferences?, key: String): JSONArray? {
        val raw = prefs?.getString(key, null) ?: return null
        return try {
            JSONArray(raw)
        } catch (failure: Throwable) {
            null
        }
    }

    fun videos(array: JSONArray?): List<StoredVideo> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                array.optJSONObject(index)?.let { StoredVideo.fromJson(it)?.let(::add) }
            }
        }
    }

    fun array(videos: List<StoredVideo>): JSONArray {
        val array = JSONArray()
        videos.forEach { array.put(it.toJson()) }
        return array
    }
}

/** Videos the user watched, newest first. */
object History {
    private const val FILE = "kimotube_history"
    private const val KEY = "videos"
    private const val MAX = 100

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    fun all(): List<StoredVideo> =
        if (::prefs.isInitialized) JsonPrefs.videos(JsonPrefs.read(prefs, KEY)) else emptyList()

    fun add(video: StoredVideo) {
        if (!::prefs.isInitialized) return
        val updated = (listOf(video) + all().filterNot { it.url == video.url }).take(MAX)
        prefs.edit().putString(KEY, JsonPrefs.array(updated).toString()).apply()
    }

    fun clear() {
        if (::prefs.isInitialized) prefs.edit().remove(KEY).apply()
    }
}

data class Playlist(
    val id: String,
    val name: String,
    val videos: List<StoredVideo>,
)

/** Local playlists; nothing here touches a YouTube account. */
object Playlists {
    private const val FILE = "kimotube_playlists"
    private const val KEY = "playlists"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    fun all(): List<Playlist> {
        if (!::prefs.isInitialized) return emptyList()
        val array = JsonPrefs.read(prefs, KEY) ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                add(
                    Playlist(
                        id = id,
                        name = item.optString("name"),
                        videos = JsonPrefs.videos(item.optJSONArray("videos")),
                    )
                )
            }
        }
    }

    fun create(name: String, first: StoredVideo?): Playlist {
        val playlist = Playlist(
            id = "pl-" + System.currentTimeMillis(),
            name = name.ifBlank { "New playlist" },
            videos = listOfNotNull(first),
        )
        save(all() + playlist)
        return playlist
    }

    fun add(playlistId: String, video: StoredVideo) {
        save(
            all().map { playlist ->
                if (playlist.id != playlistId || playlist.videos.any { it.url == video.url }) {
                    playlist
                } else {
                    playlist.copy(videos = playlist.videos + video)
                }
            }
        )
    }

    fun delete(playlistId: String) {
        save(all().filterNot { it.id == playlistId })
    }

    private fun save(playlists: List<Playlist>) {
        if (!::prefs.isInitialized) return
        val array = JSONArray()
        playlists.forEach { playlist ->
            array.put(
                JSONObject()
                    .put("id", playlist.id)
                    .put("name", playlist.name)
                    .put("videos", JsonPrefs.array(playlist.videos))
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }
}

data class DownloadEntry(
    val videoUrl: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val filePath: String,
    val downloadId: Long,
)

/** Videos downloaded to the app's own storage. */
object Downloads {
    private const val FILE = "kimotube_downloads"
    private const val KEY = "entries"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    fun all(): List<DownloadEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val array = JsonPrefs.read(prefs, KEY) ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val path = item.optString("path")
                if (path.isBlank()) continue
                add(
                    DownloadEntry(
                        videoUrl = item.optString("url"),
                        title = item.optString("title"),
                        channelName = item.optString("channel"),
                        thumbnailUrl = item.optString("thumb").takeIf { it.isNotBlank() },
                        filePath = path,
                        downloadId = item.optLong("downloadId"),
                    )
                )
            }
        }
    }

    fun find(videoUrl: String): DownloadEntry? = all().firstOrNull { it.videoUrl == videoUrl }

    fun add(entry: DownloadEntry) {
        save(all().filterNot { it.videoUrl == entry.videoUrl } + entry)
    }

    fun remove(videoUrl: String) {
        save(all().filterNot { it.videoUrl == videoUrl })
    }

    private fun save(entries: List<DownloadEntry>) {
        if (!::prefs.isInitialized) return
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject()
                    .put("url", entry.videoUrl)
                    .put("title", entry.title)
                    .put("channel", entry.channelName)
                    .put("thumb", entry.thumbnailUrl.orEmpty())
                    .put("path", entry.filePath)
                    .put("downloadId", entry.downloadId)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }
}
