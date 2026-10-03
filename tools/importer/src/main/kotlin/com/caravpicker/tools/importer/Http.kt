package com.caravpicker.tools.importer

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.Duration
import java.time.LocalDate

/**
 * Polite page fetching: at most one request a second, an honest user agent, and a cache so a
 * rerun on the same day reads pages from disk instead of asking the stores again.
 */
class Http(cacheRoot: File) {
    private val cacheDir = File(cacheRoot, LocalDate.now().toString()).apply { mkdirs() }
    private val client = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .build()
    private var lastRequestAt = 0L

    /** Pages fetched from the network this run; cached pages don't count. */
    var requestCount = 0
        private set

    fun get(url: String): String {
        val cached = File(cacheDir, cacheName(url))
        if (cached.exists()) return cached.readText()

        val wait = lastRequestAt + MIN_GAP_MILLIS - System.currentTimeMillis()
        if (wait > 0) Thread.sleep(wait)
        val request = HttpRequest.newBuilder(URI(url))
            .header("User-Agent", USER_AGENT)
            .timeout(Duration.ofSeconds(60))
            .build()
        val response = send(request)
        lastRequestAt = System.currentTimeMillis()
        requestCount++

        when (response.statusCode()) {
            200 -> Unit
            404, 410 -> skip("page is gone (HTTP ${response.statusCode()})")
            else -> error("HTTP ${response.statusCode()} from $url")
        }
        return response.body().also { cached.writeText(it) }
    }

    /** Tries a few times, since one dropped connection shouldn't end a seven-minute run. */
    private fun send(request: HttpRequest): HttpResponse<String> {
        for (attempt in 1 until ATTEMPTS) {
            try {
                return client.send(request, HttpResponse.BodyHandlers.ofString())
            } catch (e: IOException) {
                println("    ${request.uri()} failed (${e.message}), trying again")
                Thread.sleep(attempt * RETRY_PAUSE_MILLIS)
            }
        }
        return client.send(request, HttpResponse.BodyHandlers.ofString())
    }

    private fun cacheName(url: String): String =
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(32)

    private companion object {
        const val MIN_GAP_MILLIS = 1_000L
        const val ATTEMPTS = 3
        const val RETRY_PAUSE_MILLIS = 5_000L
        const val USER_AGENT = "CarAVPickerImporter/1.0 (student project; refreshes a parts list about once a month)"
    }
}
