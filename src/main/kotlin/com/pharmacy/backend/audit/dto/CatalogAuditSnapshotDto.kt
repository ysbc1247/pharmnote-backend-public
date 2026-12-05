package com.pharmacy.backend.audit.dto

import java.util.UUID

/** Explicit non-personal catalog fields; never accepts a request/metadata map or free-form reason. */
data class CatalogAuditSnapshotDto(
    val code: String? = null,
    val name: String? = null,
    val nameAbbr: String? = null,
    val active: Boolean? = null,
    val category: String? = null,
    val productFamilyId: UUID? = null,
    val familyDisplayOrder: Int? = null,
    val variantName: String? = null,
    val variantCode: String? = null,
    val baseUnitCode: String? = null,
    val packUnitName: String? = null,
    val packUnitCode: String? = null,
    val baseQuantity: Int? = null,
    val defaultPurchaseUnit: Boolean? = null,
    val memoPresent: Boolean? = null,
    val sizeOption: String? = null,
    val displayOrder: Int? = null,
    val purchaseEnabled: Boolean? = null,
) {
    fun fields(): Map<String,String?> = linkedMapOf(
        "code" to code,"name" to name,"name_abbr" to nameAbbr,"active" to active?.toString(),
        "category" to category,"product_family_id" to productFamilyId?.toString(),
        "family_display_order" to familyDisplayOrder?.toString(),"variant_name" to variantName,
        "variant_code" to variantCode,"base_unit_code" to baseUnitCode,"pack_unit_name" to packUnitName,
        "pack_unit_code" to packUnitCode,"base_quantity" to baseQuantity?.toString(),
        "default_purchase_unit" to defaultPurchaseUnit?.toString(),"memo_present" to memoPresent?.toString(),
        "size_option" to sizeOption,"display_order" to displayOrder?.toString(),
        "purchase_enabled" to purchaseEnabled?.toString(),
    )
}
