package com.pharmacy.backend.sales.service

import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.sales.dto.VehicleCourierHistoryDto
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.mapper.SalesEntityMapper
import com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class VehicleCourierHistoryService(
    private val headerRepository: SalesTransactionHeaderRepository,
    private val detailRepository: SalesTransactionDetailRepository,
    private val accountRepository: AccountRepository,
    private val variantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val mapper: SalesEntityMapper,
    private val authorizationService: AuthorizationService,
) {
    @Transactional(readOnly = true)
    fun list(actor: ActorDto, query: PageQueryDto, accountId: java.util.UUID? = null): PageResultDto<VehicleCourierHistoryDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        val page = headerRepository.findVehicleCourierHistory(
            actor.tenantId,
            actor.userId,
            accountId,
            PageRequest.of(query.page, query.size),
        )
        val details = if (page.isEmpty) emptyList() else
            detailRepository.findAllByTenantIdAndSalesTransactionIdInOrderBySalesTransactionIdAscCreatedAtAsc(
                actor.tenantId,
                page.content.map { it.id },
            )
        val accounts = if (page.isEmpty) emptyMap() else
            accountRepository.findAllByTenantIdAndIdIn(actor.tenantId, page.content.map { it.accountId }.distinct())
                .associateBy { it.id }
        val variants = if (details.isEmpty()) emptyMap() else
            variantRepository.findAllByTenantIdAndIdIn(actor.tenantId, details.map { it.productVariantId }.distinct())
                .associateBy { it.id }
        val products = if (variants.isEmpty()) emptyMap() else
            productRepository.findAllByTenantIdAndIdIn(actor.tenantId, variants.values.map { it.productId }.distinct())
                .associateBy { it.id }
        val detailsBySale = details.sortedWith(compareBy(SalesTransactionDetailEntity::createdAt)
            .thenBy { it.id.toString() }).groupBy { it.salesTransactionId }
        return PageResultDto(
            items = page.content.map { sale ->
                mapper.toVehicleCourierHistoryDto(sale).copy(
                    accountName = accounts[sale.accountId]?.name,
                    lines = detailsBySale[sale.id].orEmpty().map { detail ->
                        val variant = variants[detail.productVariantId]
                        mapper.toVehicleCourierHistoryLineDto(detail).copy(
                            productName = variant?.let { products[it.productId]?.name },
                            variantName = variant?.displayName,
                        )
                    },
                )
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }
}
