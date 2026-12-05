package com.pharmacy.backend.supplier.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "supplier")
class SupplierEntity(
    @Id
    @Column(name = "supplier_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_code", nullable = false)
    var code: String,

    @Column(name = "supplier_name", nullable = false)
    var name: String,

    @Column(name = "registration_no")
    var businessRegistrationNumber: String?,

    @Column(name = "primary_contact_name")
    var contactName: String?,

    @Column(name = "primary_phone")
    var phone: String?,

    @Column
    var email: String?,

    @Column(name = "address1")
    var address: String?,

    @Column(nullable = false)
    var active: Boolean,

    @Column(name = "courier_direct_enabled", nullable = false)
    var courierDirectEnabled: Boolean,

    @Column(name = "supplier_request_enabled", nullable = false)
    var supplierRequestEnabled: Boolean = false,

    @Column(name = "direct_purchase_enabled", nullable = false)
    var directPurchaseEnabled: Boolean = true,

    @Column(name = "warehouse_receipt_enabled", nullable = false)
    var warehouseReceiptEnabled: Boolean = false,

    @Column(name = "memo")
    var notes: String?,

    @Formula("(SELECT users.user_id FROM application_user users WHERE users.supplier_id = supplier_id AND users.tenant_id = tenant_id ORDER BY users.created_at, users.user_id LIMIT 1)")
    var supplierUserId: UUID?,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,

    @Column(name = "business_type")
    var businessType: String? = null,

    @Column(name = "business_item")
    var businessItem: String? = null,

    @Column(name = "representative_name")
    var representativeName: String? = null,

    @Column(name = "postal_code")
    var postalCode: String? = null,

    @Transient
    var addressLine1: String? = null,

    @Column(name = "address2")
    var addressLine2: String? = null,
)
