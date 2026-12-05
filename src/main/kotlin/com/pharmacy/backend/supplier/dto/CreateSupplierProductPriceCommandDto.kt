package com.pharmacy.backend.supplier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class CreateSupplierProductPriceCommandDto(
    val actor: ActorDto,
    val supplierId: UUID,
    val mappingId: UUID,
    val purchaseBaseUnitPrice: BigDecimal,
    val effectiveFrom: LocalDate,
    val changeReason: String,
    val effectiveTo: LocalDate? = null,
)
