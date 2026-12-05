package com.pharmacy.backend.account.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class UpdateAccountCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val name: String,
    val ownerUserId: UUID,
    val businessRegistrationNumber: String?,
    val pharmacyLicenseNumber: String?,
    val businessType: String?,
    val businessItem: String?,
    val licenseNumber: String?,
    val email: String?,
    val representativeName: String?,
    val primaryContactName: String?,
    val phone: String?,
    val mobilePhone: String?,
    val addressLine1: String?,
    val addressLine2: String?,
    val postalCode: String?,
    val deliveryRecipientName: String?,
    val deliveryPhone: String?,
    val deliveryAddressLine1: String?,
    val deliveryAddressLine2: String?,
    val deliveryPostalCode: String?,
    val usePrimaryContactForDelivery: Boolean?,
    val usePrimaryAddressForDelivery: Boolean?,
    val visitFrequencyCode: String?,
    val defaultPaymentAmount: BigDecimal?,
    val shareMessageTemplate: String?,
    val memo: String?,
    val creditLimit: BigDecimal?,
    val status: String,
)
