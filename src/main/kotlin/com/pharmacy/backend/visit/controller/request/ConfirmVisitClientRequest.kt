package com.pharmacy.backend.visit.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class ConfirmVisitClientRequest(
    @field:NotBlank
    @field:Size(max = 100000)
    val signatureData: String,

    @field:Pattern(regexp = "[a-f0-9]{64}")
    val signatureSha256: String,
)
