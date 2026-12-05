package com.pharmacy.backend.supplier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpsertSupplierProductCommandDto(
    val actor: ActorDto,
    val supplierId: UUID,
    val productId: UUID,
    val supplierProductCode: String?,
    val supplierProductName: String?,
    val courierDirectEnabled: Boolean,
    val status: String,
)
