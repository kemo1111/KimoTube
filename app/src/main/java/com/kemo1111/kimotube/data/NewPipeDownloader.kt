package com.kemo1111.kimotube.data

import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * Minimal HttpURLConnection based downloader for NewPipe Extractor.
 */
class NewPipeDownloader : Downloader() {

    override fun execute(request: Request): Response {
        val url = request.url()
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = request.httpMethod()
        connection.connectTimeout = 20_000
        connection.readTimeout = 20_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", USER_AGENT)

        request.headers().forEach { entry ->
            val name = entry.key
            if (name != null && !name.equals("User-Agent", ignoreCase = true)) {
                entry.value.forEach { value -> connection.addRequestProperty(name, value) }
            }
        }

        val payload = request.dataToSend()
        if (payload != null && payload.isNotEmpty()) {
            connection.doOutput = true
            connection.outputStream.use { it.write(payload) }
        }

        val code = connection.responseCode
        if (code == 429) {
            connection.disconnect()
            throw ReCaptchaException("YouTube rate limited this request (HTTP 429)", url)
        }

        val stream = if (code >= 400) connection.errorStream else connection.inputStream
        val raw = stream?.use { it.readBytes() } ?: ByteArray(0)
        val encoding = connection.contentEncoding
        val bytes = if (encoding != null && encoding.contains("gzip", ignoreCase = true)) {
            GZIPInputStream(raw.inputStream()).use { it.readBytes() }
        } else {
            raw
        }

        val headers = HashMap<String, List<String>>()
        connection.headerFields.forEach { entry ->
            val name = entry.key
            if (name != null) headers[name] = entry.value.orEmpty()
        }
        val message = connection.responseMessage.orEmpty()
        val finalUrl = connection.url.toString()
        connection.disconnect()

        return Response(code, message, headers, String(bytes, Charsets.UTF_8), finalUrl)
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
