package com.pharmacy.backend.courier.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CancelCourierRequestRequest(
    @field:NotBlank
    @field:Size(max = 500)
    val reason: String,
)
