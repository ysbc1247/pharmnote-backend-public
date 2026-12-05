package com.pharmacy.backend.schedule.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "visit_schedule")
class VisitScheduleEntity(
    @Id
    @Column(name = "visit_schedule_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "owner_user_id", nullable = false)
    var ownerUserId: UUID,

    @Column(name = "planned_visit_date", nullable = false)
    var scheduledDate: LocalDate,

    @Column(name = "completion_memo")
    var note: String?,

    @Column(nullable = false)
    var status: String,

    @Column(name = "completion_type")
    var completionType: String?,

    @Column(name = "completed_at")
    var completedAt: Instant?,

    @Column(name = "completed_by_user_id")
    var completedByUserId: UUID?,

    @Column(name = "completed_sales_transaction_id")
    var salesTransactionId: UUID?,

    @Column(name = "cancel_reason")
    var cancellationReason: String?,

    @Column(name = "cancelled_at")
    var cancelledAt: Instant?,

    @Column(name = "cancelled_by_user_id")
    var cancelledByUserId: UUID?,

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
)
