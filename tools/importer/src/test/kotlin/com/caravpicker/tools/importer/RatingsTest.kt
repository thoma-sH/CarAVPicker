package com.caravpicker.tools.importer

import com.caravpicker.core.domain.StoreRating
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Every snippet here was copied from a real store page.
class RatingsTest {
    @Test
    fun judgeMeWidgetGivesStarsAndCount() {
        val page = """<div class='jdgm-rev-widg' data-updated-at='2026-10-17T01:49:12Z' data-average-rating='4.94'
            data-number-of-reviews='53' data-number-of-questions='0'></div>"""
        assertEquals(StoreRating(4.94, 53), judgeMeRating(page))
    }

    @Test
    fun judgeMeWithNoReviewsIsNoRating() {
        val page = "<div class='jdgm-rev-widg' data-average-rating='0.00' data-number-of-reviews='0'></div>"
        assertNull(judgeMeRating(page))
        assertNull(judgeMeRating("<div class='jdgm-prev-badge' data-average-rating='5.00'></div>"))
    }

    @Test
    fun shopifyReviewsSkipsTheEmptyCopies() {
        val page = """
            var MetafieldReviews = {};
            var MetafieldReviews = {"rating":{"scale_min":"1.0","scale_max":"5.0","value":"4.5"},"rating_count":27};
        """
        assertEquals(StoreRating(4.5, 27), shopifyReviewsRating(page))
        assertNull(shopifyReviewsRating("var MetafieldReviews = {};"))
    }

    @Test
    fun ldRatingReadsNumbersAndText() {
        val numbers = storeJson.parseToJsonElement(
            """{"@type":"AggregateRating","ratingCount":5,"reviewCount":5,"ratingValue":5 }""",
        ) as JsonObject
        val text = storeJson.parseToJsonElement(
            """{"@type":"AggregateRating","ratingValue":"5.00","reviewCount":1,"bestRating":5,"worstRating":1}""",
        ) as JsonObject
        assertEquals(StoreRating(5.0, 5), ldRating(numbers))
        assertEquals(StoreRating(5.0, 1), ldRating(text))
        assertNull(ldRating(null))
    }

    @Test
    fun outOfRangeRatingsAreDropped() {
        assertNull(storeRating(5.5, 10))
        assertNull(storeRating(4.0, 0))
        assertNull(storeRating(null, 3))
    }
}
