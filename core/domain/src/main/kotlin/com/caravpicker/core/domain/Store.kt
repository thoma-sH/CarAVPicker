package com.caravpicker.core.domain

import java.net.URI
import java.net.URLEncoder

/**
 * A store the catalog's parts link to, and how its own cart takes a part. Most of them run on
 * Shopify, where one link can fill the whole checkout; the rest add one part per link.
 */
enum class Store(val displayName: String, val host: String) {
    Skar("Skar Audio", "www.skaraudio.com"),
    Sundown("Sundown Audio", "sundownaudio.com"),
    Ds18("DS18", "ds18.com"),
    Pioneer("Pioneer", "usa.pioneer"),
    CtSounds("CT Sounds", "www.ctsounds.com"),
    Down4Sound("Down4Sound", "www.down4soundshop.com"),
    WorldWideStereo("World Wide Stereo", "www.worldwidestereo.com"),
    MassiveAudio("Massive Audio", "www.massiveaudio.com"),
    Gately("Gately Audio", "gatelyaudio.com"),
    BassheadSupply("Basshead Supply", "bassheadsupply.com"),
    AudioIntensity("Audio Intensity", "audiointensity.com"),
    SoundSkins("SoundSkins", "soundskinsglobal.com"),
    GpCarAudio("GP Car Audio", "gpcaraudio.com"),
    Abt("Abt", "www.abt.com"),
    OnlineCarStereo("Online Car Stereo", "www.onlinecarstereo.com"),
    AmericanBass("American Bass", "americanbassusa.com"),
    PrvAudio("PRV Audio", "prvaudio.com"),
    SkyHigh("Sky High Car Audio", "skyhighcaraudio.com"),
    KnuKonceptz("KnuKonceptz", "www.knukonceptz.com"),
    CarToys("Car Toys", "www.cartoys.com"),
    ProAudioCenter("Pro Audio Center", "proaudiocenter.com"),
    DcPower("DC Power", "dcpowerinc.com"),
    Mechman("Mechman", "www.mechman.com"),
    XsPower("XS Power", "4xspower.com"),
    AudioControl("AudioControl", "www.audiocontrol.com"),
    Nvx("NVX", "nvx.com"),
    Stetsom("Stetsom", "stetsomusa.com"),
    Taramps("Taramps", "www.tarampsusa.com"),
    Scosche("Scosche", "www.scosche.com");

    /** Skar's cart only works through its own site, so its parts link to their page instead. */
    val hasCartLinks: Boolean get() = this != Skar

    /** True when one link can open checkout with several parts already in the cart. */
    val hasCheckoutLinks: Boolean get() = hasCartLinks && this !in setOf(Down4Sound, Abt, OnlineCarStereo, PrvAudio, SkyHigh, KnuKonceptz, Mechman)

    /** A link that puts [quantity] of [product] in this store's cart, or null when there's no such link. */
    fun addToCartUrl(product: Product, quantity: Int = 1): String? {
        val id = product.cartId?.takeIf { hasCartLinks } ?: return null
        return when (this) {
            Down4Sound, SkyHigh -> "https://$host/cart.php?action=add&product_id=$id&qty=$quantity" +
                product.cartOptions.entries.joinToString("") { (field, value) -> "&${encode(field)}=${encode(value)}" }
            Abt -> "https://$host/resources/pages/cart.php?action=add&product_id=$id&added_from=product&quantity=$quantity"
            OnlineCarStereo -> "https://$host/CarAudio/AddToCart.aspx?ProductID=$id&Qty=$quantity"
            PrvAudio, KnuKonceptz -> "https://$host/?add-to-cart=$id&quantity=$quantity"
            else -> "https://$host/cart/add?id=$id&quantity=$quantity"
        }
    }

    /** A link to this store's checkout with every one of [lines] in the cart, for stores that have one. */
    fun checkoutUrl(lines: List<BuildLine>): String? {
        if (!hasCheckoutLinks || lines.isEmpty() || lines.any { it.product.cartId == null }) return null
        return "https://$host/cart/" + lines.joinToString(",") { "${it.product.cartId}:${it.quantity}" }
    }

    companion object {
        /** The store a page belongs to, or null for a site the app doesn't know. */
        fun of(url: String): Store? {
            val host = URI(url).host ?: return null
            return entries.firstOrNull { it.host.removePrefix("www.") == host.removePrefix("www.") }
        }
    }
}

// The Charset overload of encode() needs API 33; the charset-name one works on every Android version.
private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
