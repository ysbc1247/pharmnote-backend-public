package com.pharmacy.backend.supplier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpdateSupplierCommandDto(
    val actor: ActorDto,
    val supplierId: UUID,
    val name: String,
    val businessRegistrationNumber: String?,
    val contactName: String?,
    val phone: String?,
    val email: String?,
    val address: String?,
    val courierDirectEnabled: Boolean,
    val notes: String?,
    val supplierUserId: UUID?,
    val status: String,
    val versionToken: Long,
    val changeReason: String,
)
