package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class BulkSupplierRequest(
    @field:NotBlank
    @field:Size(max = 80)
    val clientKey: String,

    @field:NotBlank
    @field:Size(max = 50)
    val code: String,

    @field:NotBlank
    @field:Size(max = 120)
    val name: String,

    @field:Size(max = 10)
    val businessRegistrationNumber: String? = null,

    @field:Size(max = 100)
    val contactName: String? = null,

    @field:Size(max = 30)
    val phone: String? = null,

    @field:Email
    @field:Size(max = 255)
    val email: String? = null,

    @field:Size(max = 500)
    val address: String? = null,

    val courierDirectEnabled: Boolean = false,

    @field:Size(max = 2000)
    val notes: String? = null,

    val supplierUserId: UUID? = null,

    @field:Valid
    @field:Size(max = 200)
    val products: List<BulkSupplierProductRequest> = emptyList(),
)
