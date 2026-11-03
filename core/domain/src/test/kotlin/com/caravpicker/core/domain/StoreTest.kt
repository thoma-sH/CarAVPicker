package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Each link pattern was tried by hand against the live store on 2026-10-19.
class StoreTest {
    private fun part(sourceUrl: String, cartId: String?, cartOptions: Map<String, String> = emptyMap()) = Product(
        id = "test-part",
        brand = "Test",
        model = "Part",
        priceCents = 10_000,
        sourceUrl = sourceUrl,
        specs = SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 50, ohms = 4.0),
        cartId = cartId,
        cartOptions = cartOptions,
    )

    @Test
    fun storeComesFromTheHostWithOrWithoutWww() {
        assertEquals(Store.Pioneer, Store.of("https://usa.pioneer/products/avh-w4500nex"))
        assertEquals(Store.WorldWideStereo, Store.of("https://worldwidestereo.com/products/x"))
        assertEquals(Store.Gately, Store.of("https://www.gatelyaudio.com/products/x"))
        assertNull(Store.of("https://www.crutchfield.com/p_123"))
    }

    @Test
    fun shopifyAddsToTheCart() {
        val pioneer = part("https://usa.pioneer/products/avh-w4500nex", "43686697238581")
        assertEquals("https://usa.pioneer/cart/add?id=43686697238581&quantity=2", Store.Pioneer.addToCartUrl(pioneer, 2))
    }

    @Test
    fun shopifyCheckoutTakesEveryLine() {
        val lines = listOf(
            BuildLine(part("https://ds18.com/products/a", "111"), 1),
            BuildLine(part("https://ds18.com/products/b", "222"), 4),
        )
        assertEquals("https://ds18.com/cart/111:1,222:4", Store.Ds18.checkoutUrl(lines))
    }

    @Test
    fun down4SoundSendsTheRequiredChoices() {
        val mid = part("https://www.down4soundshop.com/mid/", "18457", mapOf("attribute[340542]" to "1135"))
        assertEquals(
            "https://www.down4soundshop.com/cart.php?action=add&product_id=18457&qty=1&attribute%5B340542%5D=1135",
            Store.Down4Sound.addToCartUrl(mid),
        )
        assertNull(Store.Down4Sound.checkoutUrl(listOf(BuildLine(mid, 1))))
    }

    @Test
    fun abtAndOnlineCarStereoAddOnePartAtATime() {
        assertEquals(
            "https://www.abt.com/resources/pages/cart.php?action=add&product_id=97186&added_from=product&quantity=1",
            Store.Abt.addToCartUrl(part("https://www.abt.com/Focal/p/97186.html", "97186")),
        )
        assertEquals(
            "https://www.onlinecarstereo.com/CarAudio/AddToCart.aspx?ProductID=85262&Qty=1",
            Store.OnlineCarStereo.addToCartUrl(part("https://www.onlinecarstereo.com/CarAudio/p_85262_Sony.aspx", "85262")),
        )
    }

    @Test
    fun prvAddsOnePartAtATime() {
        // Checked 2026-11-02: the link puts the tweeters in the cart of whoever opens it.
        val tweeter = part("https://prvaudio.com/products/tw700ti-cr/", "9826")
        assertEquals("https://prvaudio.com/?add-to-cart=9826&quantity=2", Store.PrvAudio.addToCartUrl(tweeter, 2))
        assertNull(Store.PrvAudio.checkoutUrl(listOf(BuildLine(tweeter, 2))))
    }

    @Test
    fun thePriceTableListsEveryStoreCheapestFirst() {
        val atPioneer = part("https://usa.pioneer/products/dmh-w4660nex", "111").copy(
            priceCents = 70_000,
            offers = listOf(Offer("https://www.onlinecarstereo.com/CarAudio/p_1_Pioneer_DMH-W4660NEX.aspx", 65_000, cartId = "1")),
        )
        val listings = atPioneer.atEveryStore()
        assertEquals(listOf(Store.OnlineCarStereo, Store.Pioneer), listings.map { it.store })
        assertEquals(listOf(65_000, 70_000), listings.map { it.priceCents })
        assertEquals("1", listings[0].cartId)
    }

    @Test
    fun skarAndMissingIdsHaveNoCartLink() {
        assertNull(Store.Skar.addToCartUrl(part("https://www.skaraudio.com/products/evl", "EVL-12-D2")))
        assertNull(Store.Pioneer.addToCartUrl(part("https://usa.pioneer/products/x", null)))
        assertNull(Store.Pioneer.checkoutUrl(listOf(BuildLine(part("https://usa.pioneer/products/x", null), 1))))
    }
}
