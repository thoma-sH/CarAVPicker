package com.caravpicker.tools.importer

import com.caravpicker.core.domain.Product

/**
 * The catalog is every part that passed the final checks, sorted by category and id so a rerun
 * changes as few lines of catalog.json as possible.
 */
fun select(parts: List<Product>): List<Product> = parts.sortedWith(compareBy({ it.category }, { it.id }))
