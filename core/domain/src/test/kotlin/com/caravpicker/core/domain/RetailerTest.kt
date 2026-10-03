package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RetailerTest {
    @Test
    fun amazonEncodesQuery() {
        assertEquals(
            "https://www.amazon.com/s?k=Skar+Audio+EVL-12+D2",
            Retailer.Amazon.searchUrl("Skar Audio EVL-12 D2"),
        )
    }

    @Test
    fun down4SoundEncodesQuery() {
        assertEquals(
            "https://www.down4soundshop.com/search.php?search_query=Sundown+Audio+SA-12+D2",
            Retailer.Down4Sound.searchUrl("Sundown Audio SA-12 D2"),
        )
    }

    @Test
    fun crutchfieldJoinsWordsWithUnderscores() {
        assertEquals(
            "https://www.crutchfield.com/shopsearch/Kicker_CompR_12.html",
            Retailer.Crutchfield.searchUrl(" Kicker  CompR 12 "),
        )
    }

    @Test
    fun crutchfieldEncodesSlashes() {
        assertEquals(
            "https://www.crutchfield.com/shopsearch/KnuKonceptz_1%2F0_kit.html",
            Retailer.Crutchfield.searchUrl("KnuKonceptz 1/0 kit"),
        )
    }
}
