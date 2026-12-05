package com.pharmacy.backend.catalog.facade

import com.pharmacy.backend.catalog.dto.ProductFamilyDto
import com.pharmacy.backend.catalog.service.ProductFamilyService
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class ProductFamilyFacade(
    private val productFamilyService: ProductFamilyService,
) {
    fun list(actor: ActorDto, query: String?, active: Boolean?, page: Int, size: Int) =
        productFamilyService.list(actor, query, active, page, size)

    fun get(actor: ActorDto, familyId: UUID): ProductFamilyDto =
        productFamilyService.get(actor, familyId)

    fun create(
        actor: ActorDto,
        familyCode: String?,
        name: String,
        categoryId: UUID?,
        displayOrder: Int,
        memo: String?,
        active: Boolean,
        products: List<Pair<UUID, Int>>,
    ) = productFamilyService.create(
        actor, familyCode, name, categoryId, displayOrder, memo, active, products,
    )

    fun update(
        actor: ActorDto,
        familyId: UUID,
        familyCode: String?,
        name: String,
        categoryId: UUID?,
        displayOrder: Int,
        memo: String?,
        entityVersion: Long,
        changeReason: String,
    ) = productFamilyService.update(
        actor, familyId, familyCode, name, categoryId, displayOrder, memo, entityVersion, changeReason,
    )

    fun replaceChildren(
        actor: ActorDto,
        familyId: UUID,
        products: List<Pair<UUID, Int>>,
        entityVersion: Long,
        changeReason: String,
    ) = productFamilyService.replaceChildren(actor, familyId, products, entityVersion, changeReason)

    fun deactivate(
        actor: ActorDto,
        familyId: UUID,
        entityVersion: Long,
        changeReason: String,
    ) = productFamilyService.deactivate(actor, familyId, entityVersion, changeReason)
}
