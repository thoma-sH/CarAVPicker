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

/** Product photos are shot on white, so they sit on a light tile; offline it shows the category drawing. */
@Composable
fun PartImage(product: Product, modifier: Modifier = Modifier) {
    val drawing = painterResource(product.category.iconRes())
    AsyncImage(
        model = product.imageUrl,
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
