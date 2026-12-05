package com.pharmacy.backend.purchase.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.util.UUID

data class CreatePurchaseRequest(
    val supplierId: UUID,
    val stockLocationId: UUID,
    val transactionDate: LocalDate,
    val purchaserUserId: UUID,

    @field:NotEmpty(message = "{validation.lines.required}")
    @field:Size(max = 100)
    @field:Valid
    val lines: List<PurchaseLineRequest>,

    @field:Size(max = 1000, message = "{validation.transactionNote.size}")
    val note: String?,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
