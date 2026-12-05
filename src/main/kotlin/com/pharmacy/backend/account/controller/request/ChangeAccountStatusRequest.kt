package com.pharmacy.backend.account.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class ChangeAccountStatusRequest(
    @field:Pattern(regexp = "active|inactive", message = "{validation.status.invalid}")
    val status: String,

    @field:NotBlank
    @field:Size(max = 500)
    val reason: String,
)
