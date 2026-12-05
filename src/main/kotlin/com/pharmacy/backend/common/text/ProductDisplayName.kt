package com.pharmacy.backend.common.text

import java.util.Locale

private val displayWhitespace = Regex("[\\s\\p{Z}]+")

/** Keep distinct options while avoiding repeated legacy composite names. */
fun productDisplayName(productName: String?, variantName: String?, separator: String = " "): String {
    val product = productName.orEmpty().trim().replace(displayWhitespace, " ")
    val variant = variantName.orEmpty().trim().replace(displayWhitespace, " ")
    if (product.isEmpty()) return variant.ifEmpty { "제품 정보 확인 중" }
    if (variant.isEmpty()) return product

    val productKey = product.lowercase(Locale.ROOT)
    val variantKey = variant.lowercase(Locale.ROOT)
    if (productKey == variantKey) return product
    if (listOf(" ", "·", "· ", "/", "/ ").any { productKey.endsWith("$it$variantKey") }) return product
    if (listOf(" ", "·", " ·", "/", " /").any { variantKey.startsWith("$productKey$it") }) return variant
    return "$product$separator$variant"
}
