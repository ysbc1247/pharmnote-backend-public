package com.pharmacy.backend.sales.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CreateSalesTransactionRequest(
    val accountId: UUID,
    val visitSessionId: UUID?,

    @field:Pattern(
        regexp = "visit_sale|return|sample",
        message = "{validation.transactionType.invalid}",
    )
    val transactionType: String,

    @field:NotEmpty(message = "{validation.lines.required}")
    @field:Size(max = 100)
    @field:Valid
    val lines: List<SalesLineRequest>,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val discountAmount: BigDecimal,

    @field:Size(max = 500, message = "{validation.storageKey.size}")
    val signatureStorageKey: String?,

    @field:Pattern(
        regexp = "[a-fA-F0-9]{64}",
        message = "{validation.sha256.invalid}",
    )
    val signatureSha256: String?,

    val transactionAt: Instant,

    @field:Size(max = 1000, message = "{validation.transactionNote.size}")
    val note: String?,

    @field:Pattern(
        regexp = "manual|vehicle_courier",
        message = "{validation.salesChannel.invalid}",
    )
    val salesChannel: String? = null,

    @field:Size(max = 500, message = "{validation.transactionNote.size}")
    val deliveryMemo: String? = null,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
