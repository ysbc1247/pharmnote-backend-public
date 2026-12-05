package com.pharmacy.backend.account.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class UpdateAccountRequest(
    @field:NotBlank(message = "{validation.account.name.required}")
    @field:Size(max = 180, message = "{validation.account.name.size}")
    val name: String,

    val ownerUserId: UUID,

    @field:Size(max = 12, message = "{validation.registrationNumber.size}")
    val businessRegistrationNumber: String?,

    @field:Size(max = 50, message = "{validation.licenseNumber.size}")
    val pharmacyLicenseNumber: String?,

    @field:Size(max = 100)
    val businessType: String? = null,

    @field:Size(max = 100)
    val businessItem: String? = null,

    @field:Size(max = 50, message = "{validation.licenseNumber.size}")
    val licenseNumber: String? = null,

    @field:Email
    @field:Size(max = 254)
    val email: String? = null,

    @field:Size(max = 100, message = "{validation.personName.size}")
    val representativeName: String?,

    @field:Size(max = 100, message = "{validation.personName.size}")
    val primaryContactName: String?,

    @field:Size(max = 30, message = "{validation.phone.size}")
    val phone: String?,

    @field:Size(max = 30, message = "{validation.phone.size}")
    val mobilePhone: String?,

    @field:Size(max = 250, message = "{validation.address.size}")
    val addressLine1: String?,

    @field:Size(max = 250, message = "{validation.address.size}")
    val addressLine2: String?,

    @field:Size(max = 20, message = "{validation.postalCode.size}")
    val postalCode: String?,

    @field:Size(max = 100, message = "{validation.personName.size}")
    val deliveryRecipientName: String?,

    @field:Size(max = 30, message = "{validation.phone.size}")
    val deliveryPhone: String?,

    @field:Size(max = 250, message = "{validation.address.size}")
    val deliveryAddressLine1: String?,

    @field:Size(max = 250, message = "{validation.address.size}")
    val deliveryAddressLine2: String?,

    @field:Size(max = 20, message = "{validation.postalCode.size}")
    val deliveryPostalCode: String?,

    val usePrimaryContactForDelivery: Boolean?,

    val usePrimaryAddressForDelivery: Boolean?,

    @field:Size(max = 50)
    val visitFrequencyCode: String?,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val defaultPaymentAmount: BigDecimal?,

    @field:Size(max = 2000)
    val shareMessageTemplate: String?,

    @field:Size(max = 2000)
    val memo: String?,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val creditLimit: BigDecimal?,

    @field:Pattern(regexp = "active|inactive", message = "{validation.status.invalid}")
    val status: String,
)
