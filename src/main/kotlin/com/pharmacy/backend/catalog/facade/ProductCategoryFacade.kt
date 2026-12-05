package com.pharmacy.backend.catalog.facade

import com.pharmacy.backend.catalog.service.ProductCategoryService
import com.pharmacy.backend.common.security.ActorDto
import org.springframework.stereotype.Component

@Component
class ProductCategoryFacade(
    private val productCategoryService: ProductCategoryService,
) {
    fun list(actor: ActorDto, active: Boolean?) = productCategoryService.list(actor, active)
}
