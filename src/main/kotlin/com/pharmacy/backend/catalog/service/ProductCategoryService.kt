package com.pharmacy.backend.catalog.service

import com.pharmacy.backend.catalog.dto.ProductCategoryDto
import com.pharmacy.backend.catalog.entity.ProductCategoryEntity
import com.pharmacy.backend.catalog.repository.ProductCategoryRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ProductCategoryService(
    private val productCategoryRepository: ProductCategoryRepository,
    private val authorizationService: AuthorizationService,
) {
    @Transactional(readOnly = true)
    fun list(actor: ActorDto, active: Boolean?): List<ProductCategoryDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val categories = if (active == null) {
            productCategoryRepository.findAllByTenantIdOrderByNameAsc(actor.tenantId)
        } else {
            productCategoryRepository.findAllByTenantIdAndActiveOrderByNameAsc(actor.tenantId, active)
        }
        return categories.map(::toDto)
    }

    @Transactional(readOnly = true)
    fun requireActive(tenantId: UUID, categoryId: UUID?): ProductCategoryEntity? = categoryId?.let {
        productCategoryRepository.findByTenantIdAndId(tenantId, it)
            ?.takeIf(ProductCategoryEntity::active)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }

    fun toDto(entity: ProductCategoryEntity) = ProductCategoryDto(
        id = entity.id,
        name = entity.name,
        active = entity.active,
        versionToken = entity.entityVersion,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
    )
}
