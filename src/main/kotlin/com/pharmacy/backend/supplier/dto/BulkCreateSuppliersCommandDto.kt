package com.pharmacy.backend.supplier.dto

import com.pharmacy.backend.common.security.ActorDto

data class BulkCreateSuppliersCommandDto(
    val actor: ActorDto,
    val changeReason: String,
    val suppliers: List<BulkSupplierCommandDto>,
)
