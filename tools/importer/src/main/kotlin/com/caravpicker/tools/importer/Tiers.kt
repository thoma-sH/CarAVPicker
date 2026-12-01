package com.caravpicker.tools.importer

import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.Tier
import kotlinx.serialization.Serializable

/**
 * One line of tiers.json, which I fill in by hand: parts of [brand] whose model matches the
 * [model] pattern get [tier]. [category] narrows it when a brand reuses a series name.
 */
@Serializable
class TierRule(
    val brand: String,
    val category: PartCategory? = null,
    val model: String,
    val tier: Tier,
)

/** The tier of the first rule that matches [product], or null when none does. */
fun tierOf(product: Product, rules: List<TierRule>): Tier? {
    for (rule in rules) {
        if (!rule.brand.equals(product.brand, ignoreCase = true)) continue
        if (rule.category != null && rule.category != product.category) continue
        if (Regex(rule.model, RegexOption.IGNORE_CASE).containsMatchIn(product.model)) return rule.tier
    }
    return null
}
