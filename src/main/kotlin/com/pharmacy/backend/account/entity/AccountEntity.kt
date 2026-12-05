package com.pharmacy.backend.account.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "account")
class AccountEntity(
    @Id
    @Column(name = "account_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_code", nullable = false)
    var code: String,

    @Column(name = "account_name", nullable = false)
    var name: String,

    @Column(name = "current_owner_user_id", nullable = false)
    var ownerUserId: UUID,

    @Column(name = "registration_no")
    var businessRegistrationNumber: String?,

    @Column(name = "healthcare_provider_code")
    var pharmacyLicenseNumber: String?,

    @Column(name = "business_type")
    var businessType: String? = null,

    @Column(name = "business_item")
    var businessItem: String? = null,

    @Column(name = "representative_name")
    var representativeName: String?,

    @Column(name = "primary_contact_name")
    var primaryContactName: String?,

    @Column(name = "office_phone")
    var phone: String?,

    @Column(name = "mobile_phone")
    var mobilePhone: String?,

    @Column(name = "address1")
    var addressLine1: String?,

    @Column(name = "address2")
    var addressLine2: String?,

    @Column(name = "postal_code")
    var postalCode: String?,

    @Column(name = "default_delivery_recipient_name")
    var deliveryRecipientName: String?,

    @Column(name = "default_delivery_phone")
    var deliveryPhone: String?,

    @Column(name = "default_delivery_address1")
    var deliveryAddressLine1: String?,

    @Column(name = "default_delivery_address2")
    var deliveryAddressLine2: String?,

    @Column(name = "default_delivery_postal_code")
    var deliveryPostalCode: String?,

    @Column(name = "use_primary_contact_for_delivery", nullable = false)
    var usePrimaryContactForDelivery: Boolean,

    @Column(name = "use_primary_address_for_delivery", nullable = false)
    var usePrimaryAddressForDelivery: Boolean,

    @Column(name = "visit_frequency_code")
    var visitFrequencyCode: String?,

    @Column(name = "default_payment_amount")
    var defaultPaymentAmount: BigDecimal?,

    @Column(name = "share_message_template")
    var shareMessageTemplate: String?,

    @Column(name = "memo")
    var memo: String?,

    @Column(name = "current_receivable_amount_cache", nullable = false)
    var currentReceivableBalance: BigDecimal,

    @Column(name = "credit_limit")
    var creditLimit: BigDecimal?,

    @Formula("(SELECT MAX(visit.completed_at) FROM visit_session_header visit WHERE visit.tenant_id = tenant_id AND visit.account_id = account_id)")
    val lastVisitAt: Instant?,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "receivable_version", nullable = false)
    var receivableVersion: Long,

    @Column(name = "active", nullable = false)
    var active: Boolean,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,

    @Column(name = "license_number")
    var licenseNumber: String? = null,

    @Column(name = "email")
    var email: String? = null,
)
