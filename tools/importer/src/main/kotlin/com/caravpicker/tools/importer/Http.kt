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

    /** Stores that refused HTTP/1.1; they get HTTP/2 from then on. */
    private val http2Hosts = mutableSetOf<String>()

    /** Stores that turned a request down this run with an error like 403, even after the retries. */
    val refusedHosts = mutableSetOf<String>()

    /** Pages fetched from the network this run; cached pages don't count. */
    var requestCount = 0
        private set

    fun get(url: String): String {
        val cached = File(cacheDir, cacheName(url))
        if (cached.exists()) return cached.readText()

        val wait = lastRequestAt + MIN_GAP_MILLIS - System.currentTimeMillis()
        if (wait > 0) Thread.sleep(wait)
        // Shopify stores like Sundown and American Bass answer Java's HTTP/2 requests with "busy"
        // (429), and keep saying it for a while, but serve HTTP/1.1 normally. Online Car Stereo
        // refuses HTTP/1.1 (403) and serves HTTP/2. So every store starts on HTTP/1.1, and one
        // that refuses it switches to HTTP/2 for the rest of the run.
        val host = URI(url).host
        var request = requestFor(url, if (host in http2Hosts) HttpClient.Version.HTTP_2 else HttpClient.Version.HTTP_1_1)
        var response = send(request)
        if (response.statusCode() == 403 && host !in http2Hosts) {
            http2Hosts.add(host)
            request = requestFor(url, HttpClient.Version.HTTP_2)
            response = send(request)
        }
        // A store that is still busy gets a pause, then another try. Shopify stores can stay busy
        // for a few minutes, so they get several tries before the run gives up.
        var tries = 1
        while (response.statusCode() == 429 && tries < BUSY_TRIES) {
            val pause = response.headers().firstValue("Retry-After").orElse("").toLongOrNull() ?: BUSY_PAUSE_SECONDS
            println("    $url: the store is busy, waiting $pause s")
            Thread.sleep(pause * 1000)
            response = send(request)
            tries++
        }
        lastRequestAt = System.currentTimeMillis()
        requestCount++

        when (response.statusCode()) {
            200 -> Unit
            404, 410 -> skip("page is gone (HTTP ${response.statusCode()})")
            else -> {
                refusedHosts.add(host)
                error("HTTP ${response.statusCode()} from $url")
            }
        }
        return response.body().also { cached.writeText(it) }
    }

    private fun requestFor(url: String, version: HttpClient.Version): HttpRequest =
        HttpRequest.newBuilder(URI(url))
            .version(version)
            .header("User-Agent", USER_AGENT)
            .timeout(Duration.ofSeconds(60))
            .build()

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
        const val BUSY_PAUSE_SECONDS = 60L
        const val BUSY_TRIES = 6
        const val USER_AGENT = "CarAVPickerImporter/1.0 (student project; refreshes a parts list once a day)"
    }
}
