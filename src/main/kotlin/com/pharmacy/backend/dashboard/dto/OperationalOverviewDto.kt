package com.pharmacy.backend.dashboard.dto

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class OperationalOverviewDto(
    val businessDate: LocalDate,
    val visitWindowEndDate: LocalDate,
    val activeUserCount: Long,
    val lockedUserCount: Long,
    val pendingActivationUserCount: Long,
    val activeAccountCount: Long,
    val inactiveAccountCount: Long,
    val salesRepCount: Long,
    val activeProductCount: Long,
    val activeSupplierCount: Long,
    val courierSupplierCount: Long,
    val upcomingVisitCount: Long,
    val overdueVisitCount: Long,
    val notReadyProductCount: Long,
    val missingProductPriceCount: Long,
    val missingSupplierPriceCount: Long,
    val futureProductPriceCount: Long,
    val futureSupplierPriceCount: Long,
    val owners: List<OwnerLoadDto>,
    val recentTransfers: List<RecentTransferDto>,
)

data class OwnerLoadDto(
    val userId: UUID,
    val userName: String,
    val activeAccountCount: Long,
    val scheduledVisitCount: Long,
)

data class RecentTransferDto(
    val transferId: UUID,
    val accountId: UUID,
    val accountName: String,
    val fromOwnerName: String,
    val toOwnerName: String,
    val transferredAt: Instant,
)
