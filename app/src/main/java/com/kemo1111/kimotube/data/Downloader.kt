package com.kemo1111.kimotube.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * Downloads use the system DownloadManager with the muxed progressive stream, which is a
 * single playable file. Adaptive manifests are not downloadable this way.
 */
object VideoDownloader {

    fun start(context: Context, details: VideoDetails, sourceUrl: String): DownloadEntry? {
        val fileName = "kimotube-" + details.url.hashCode() + ".mp4"
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: return null
        if (!directory.exists()) directory.mkdirs()
        val target = File(directory, fileName)

        val request = DownloadManager.Request(Uri.parse(sourceUrl))
            .setTitle(details.title)
            .setDescription(details.channelName)
            .addRequestHeader("User-Agent", NewPipeDownloader.USER_AGENT)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_MOVIES, fileName)
            .setAllowedOverMetered(true)

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = manager.enqueue(request)
        val entry = DownloadEntry(
            videoUrl = details.url,
            title = details.title,
            channelName = details.channelName,
            thumbnailUrl = details.channelAvatarUrl,
            filePath = target.absolutePath,
            downloadId = id,
        )
        Downloads.add(entry)
        return entry
    }
}
