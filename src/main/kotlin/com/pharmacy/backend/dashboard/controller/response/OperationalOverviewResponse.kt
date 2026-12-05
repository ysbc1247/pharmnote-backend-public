package com.pharmacy.backend.dashboard.controller.response

import com.pharmacy.backend.dashboard.dto.OperationalOverviewDto
import com.pharmacy.backend.dashboard.dto.OwnerLoadDto
import com.pharmacy.backend.dashboard.dto.RecentTransferDto

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class OperationalOverviewResponse(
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
    val owners: List<OwnerLoadResponse>,
    val recentTransfers: List<RecentTransferResponse>,
) {
    companion object {
        fun from(dto: OperationalOverviewDto) = OperationalOverviewResponse(
            businessDate = dto.businessDate,
            visitWindowEndDate = dto.visitWindowEndDate,
            activeUserCount = dto.activeUserCount,
            lockedUserCount = dto.lockedUserCount,
            pendingActivationUserCount = dto.pendingActivationUserCount,
            activeAccountCount = dto.activeAccountCount,
            inactiveAccountCount = dto.inactiveAccountCount,
            salesRepCount = dto.salesRepCount,
            activeProductCount = dto.activeProductCount,
            activeSupplierCount = dto.activeSupplierCount,
            courierSupplierCount = dto.courierSupplierCount,
            upcomingVisitCount = dto.upcomingVisitCount,
            overdueVisitCount = dto.overdueVisitCount,
            notReadyProductCount = dto.notReadyProductCount,
            missingProductPriceCount = dto.missingProductPriceCount,
            missingSupplierPriceCount = dto.missingSupplierPriceCount,
            futureProductPriceCount = dto.futureProductPriceCount,
            futureSupplierPriceCount = dto.futureSupplierPriceCount,
            owners = dto.owners.map(OwnerLoadResponse::from),
            recentTransfers = dto.recentTransfers.map(RecentTransferResponse::from),
        )
    }
}

data class OwnerLoadResponse(
    val userId: UUID,
    val userName: String,
    val activeAccountCount: Long,
    val scheduledVisitCount: Long,
) {
    companion object {
        fun from(dto: OwnerLoadDto) = OwnerLoadResponse(
            dto.userId, dto.userName, dto.activeAccountCount, dto.scheduledVisitCount,
        )
    }
}

data class RecentTransferResponse(
    val transferId: UUID,
    val accountId: UUID,
    val accountName: String,
    val fromOwnerName: String,
    val toOwnerName: String,
    val transferredAt: Instant,
) {
    companion object {
        fun from(dto: RecentTransferDto) = RecentTransferResponse(
            dto.transferId, dto.accountId, dto.accountName, dto.fromOwnerName,
            dto.toOwnerName, dto.transferredAt,
        )
    }
}
