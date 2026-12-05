package com.pharmacy.backend.visit.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class StartVisitSessionRequest(
    val visitScheduleId: UUID?,

    @field:Size(max = 1000, message = "{validation.transactionNote.size}")
    val note: String?,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
