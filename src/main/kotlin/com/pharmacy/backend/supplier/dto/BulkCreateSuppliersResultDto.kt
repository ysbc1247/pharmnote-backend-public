package com.pharmacy.backend.supplier.dto

data class BulkCreateSuppliersResultDto(
    val suppliers: List<Pair<String, SupplierDto>>,
    val createdMappingCount: Int,
    val createdPriceCount: Int,
)
