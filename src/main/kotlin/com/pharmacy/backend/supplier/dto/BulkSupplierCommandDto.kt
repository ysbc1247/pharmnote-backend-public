package com.pharmacy.backend.supplier.dto

import java.util.UUID

data class BulkSupplierCommandDto(
    val clientKey: String,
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
    val products: List<BulkSupplierProductCommandDto>,
)
