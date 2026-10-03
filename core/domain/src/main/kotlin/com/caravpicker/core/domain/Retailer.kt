package com.caravpicker.core.domain

import java.net.URLEncoder

enum class Retailer(val displayName: String) {
    Down4Sound("Down4Sound"),
    Crutchfield("Crutchfield"),
    Amazon("Amazon");

    fun searchUrl(query: String): String = when (this) {
        Down4Sound -> "https://www.down4soundshop.com/search.php?search_query=${encode(query)}"
        Crutchfield -> "https://www.crutchfield.com/shopsearch/${encode(query.trim().replace(whitespace, "_"))}.html"
        Amazon -> "https://www.amazon.com/s?k=${encode(query)}"
    }
}

private val whitespace = Regex("\\s+")

// The Charset overload of encode() needs API 33; the charset-name one works on every Android version.
private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
