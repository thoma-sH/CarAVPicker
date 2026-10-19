package com.caravpicker.core.ui

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.ui.graphics.toArgb
import com.caravpicker.core.ui.theme.Surface

/**
 * Opens a store page in a Custom Tab: the store's own site, cart and checkout, shown on top of
 * the app so the back button comes straight back to the build. The phone's browser supplies the
 * saved cards and addresses.
 */
fun openStoreLink(context: Context, url: String) {
    val toolbar = CustomTabColorSchemeParams.Builder().setToolbarColor(Surface.toArgb()).build()
    CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setDefaultColorSchemeParams(toolbar)
        .build()
        .launchUrl(context, Uri.parse(url))
}
