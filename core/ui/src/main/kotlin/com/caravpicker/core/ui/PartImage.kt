package com.caravpicker.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.caravpicker.core.domain.Product
import com.caravpicker.core.ui.theme.PhotoBackground

/**
 * Product photos are shot on white, so they sit on a light tile; offline it shows the category
 * drawing. List rows pass [thumbnail] so they download a small copy instead of the full photo.
 */
@Composable
fun PartImage(product: Product, modifier: Modifier = Modifier, thumbnail: Boolean = false) {
    val drawing = painterResource(product.category.iconRes())
    AsyncImage(
        model = if (thumbnail) thumbnailUrl(product.imageUrl) else product.imageUrl,
        contentDescription = null,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(PhotoBackground)
            .padding(4.dp),
        placeholder = drawing,
        error = drawing,
        fallback = drawing,
        contentScale = ContentScale.Fit,
    )
}

/**
 * Shopify and BigCommerce resize a photo to the size its link asks for. The catalog's links ask
 * for 600 pixels, which a 56 dp row doesn't need, so this asks for 200. Other stores' links are
 * left as they are.
 */
fun thumbnailUrl(url: String?): String? = url
    ?.replace("width=600", "width=200")
    ?.replace("/stencil/600x600/", "/stencil/200x200/")
