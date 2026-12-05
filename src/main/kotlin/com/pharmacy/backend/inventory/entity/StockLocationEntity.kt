package com.pharmacy.backend.inventory.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "stock_location")
class StockLocationEntity(
    @Id
    @Column(name = "stock_location_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "location_code", nullable = false)
    val code: String,

    @Column(name = "location_name", nullable = false)
    val name: String,

    @Column(name = "location_type", nullable = false)
    val locationType: String,

    @Column(name = "owner_user_id")
    val ownerUserId: UUID?,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    val status: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    val updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    val entityVersion: Long,
)
