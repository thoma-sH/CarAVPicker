package com.caravpicker.tools.importer

import com.caravpicker.core.domain.PowerRating
import org.jsoup.Jsoup

/**
 * Spec rows from a store page, looked up by label without caring about case, spacing or a
 * trailing colon. Empty placeholders like "/" or "N/A" count as missing, and when a label
 * repeats, the first real value wins.
 */
class SpecTable(rows: List<Pair<String, String>>) {
    private val rows = linkedMapOf<String, String>()

    init {
        for ((label, value) in rows) {
            val text = value.trim()
            if (text.isNotEmpty() && text !in PLACEHOLDERS) this.rows.putIfAbsent(normalizeLabel(label), text)
        }
    }

    val isEmpty: Boolean get() = rows.isEmpty()

    /** Every row, with its label lowercased the way [get] compares them. */
    val entries: Map<String, String> get() = rows

    /** The value of the first of [labels] that the table has. */
    operator fun get(vararg labels: String): String? =
        labels.firstNotNullOfOrNull { rows[normalizeLabel(it)] }

    /** RMS ratings from rows like "RMS Power at 2 Ohms" = "800 Watts x 1 Channel", 4 Ω first. */
    fun ratings(): List<PowerRating> =
        rows.mapNotNull { (label, value) -> ratingFromRow(label, value) }
            .filter { it.ohms in AMP_LOADS }
            .distinctBy { it.ohms }
            .sortedByDescending { it.ohms }

    private companion object {
        val PLACEHOLDERS = setOf("/", "-", "--", "—", "N/A", "n/a", "NA")
    }
}

fun normalizeLabel(label: String): String =
    label.lowercase()
        .replace("ω", " ohm")
        .replace(Regex("""[\s:]+"""), " ")
        .trim()

/** The label and first value of every two-column row in an HTML fragment's tables. */
fun tableRows(html: String?): List<Pair<String, String>> =
    Jsoup.parse(html.orEmpty()).select("tr").mapNotNull { row ->
        val cells = row.select("td, th")
        if (cells.size >= 2) cells[0].text() to cells[1].text() else null
    }

/** Description HTML as one line of plain text. Non-breaking spaces become plain ones, since regex \s skips them. */
fun plainText(html: String?): String = Jsoup.parse(html.orEmpty()).text().replace('\u00a0', ' ')
