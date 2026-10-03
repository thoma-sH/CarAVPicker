package com.caravpicker.tools.importer

import com.caravpicker.core.domain.Product
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/** One store the importer reads parts from. */
interface Source {
    val name: String

    fun load(http: Http): SourceResult
}

/** The parts a store gave us, and the items left out with the reason why. */
class SourceResult(val source: String) {
    val products = mutableListOf<Product>()
    val skipped = mutableListOf<Skip>()

    /** Builds one part, or notes why [item] was left out when the build calls [skip]. */
    fun add(item: String, build: () -> Product) {
        try {
            products += build()
        } catch (e: SkipException) {
            skip(item, e.reason)
        }
    }

    fun skip(item: String, reason: String) {
        skipped += Skip(item, reason)
    }
}

data class Skip(val item: String, val reason: String)

class SkipException(val reason: String) : Exception(reason)

/** Stops building the current part. The importer reports [reason] and moves on to the next one. */
fun skip(reason: String): Nothing = throw SkipException(reason)

/** Store pages carry far more fields than the importer reads. */
val storeJson = Json { ignoreUnknownKeys = true }

/** "skar" and "RP-1200.1D" → "skar-rp-1200-1d". "v.3" becomes "v3" so versions read naturally. */
fun productId(brandKey: String, model: String): String =
    "$brandKey-$model".lowercase()
        .replace(Regex("""\bv\.(\d)"""), "v$1")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')

fun cents(dollars: Double): Int = (dollars * 100).roundToInt()
