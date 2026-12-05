package com.pharmacy.backend.supplier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CreateSupplierCommandDto(
    val actor: ActorDto,
    val code: String,
    val name: String,
    val businessRegistrationNumber: String?,
    val contactName: String?,
    val phone: String?,
    val email: String?,
    val address: String?,
    val courierDirectEnabled: Boolean,
    val notes: String?,
    val supplierUserId: UUID?,
)
