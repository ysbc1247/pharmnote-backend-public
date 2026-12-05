package com.pharmacy.backend.courier.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class UpdateCourierRequestRequest(
    @field:NotEmpty
    @field:Size(max = 100)
    @field:Valid
    val lines: List<CourierRequestLineRequest>,
    @field:Size(max = 1000)
    val note: String?,
)
