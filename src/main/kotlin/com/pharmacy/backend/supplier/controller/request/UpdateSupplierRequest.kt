package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.util.UUID

data class UpdateSupplierRequest(
    @field:NotBlank(message = "{validation.supplier.name.required}")
    @field:Size(max = 120, message = "{validation.supplier.name.size}")
    val name: String,

    @field:Size(max = 10, message = "{validation.registrationNumber.size}")
    val businessRegistrationNumber: String?,

    @field:Size(max = 100, message = "{validation.personName.size}")
    val contactName: String?,

    @field:Size(max = 30, message = "{validation.phone.size}")
    val phone: String?,

    @field:Email(message = "{validation.email.invalid}")
    @field:Size(max = 255, message = "{validation.email.size}")
    val email: String?,

    @field:Size(max = 500, message = "{validation.supplier.address.size}")
    val address: String?,

    val courierDirectEnabled: Boolean = false,

    @field:Size(max = 2000)
    val notes: String? = null,

    val supplierUserId: UUID?,

    @field:Pattern(regexp = "active|inactive", message = "{validation.status.invalid}")
    val status: String,

    @field:Min(0)
    val versionToken: Long,

    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,
)
