package com.pharmacy.backend.supplier.controller.response

import com.pharmacy.backend.supplier.dto.BulkCreateSuppliersResultDto

data class BulkSupplierResultResponse(
    val clientKey: String,
    val supplier: SupplierResponse,
)

data class BulkSuppliersCreateResponse(
    val suppliers: List<BulkSupplierResultResponse>,
    val createdSupplierCount: Int,
    val createdMappingCount: Int,
    val createdPriceCount: Int,
) {
    companion object {
        fun from(dto: BulkCreateSuppliersResultDto) = BulkSuppliersCreateResponse(
            suppliers = dto.suppliers.map { (clientKey, supplier) ->
                BulkSupplierResultResponse(clientKey, SupplierResponse.from(supplier))
            },
            createdSupplierCount = dto.suppliers.size,
            createdMappingCount = dto.createdMappingCount,
            createdPriceCount = dto.createdPriceCount,
        )
    }
}
