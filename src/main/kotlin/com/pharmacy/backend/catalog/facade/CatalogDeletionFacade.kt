package com.pharmacy.backend.catalog.facade

import com.pharmacy.backend.catalog.dto.DeleteCatalogCommandDto
import com.pharmacy.backend.catalog.service.CatalogDeletionService
import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class CatalogDeletionFacade(private val service: CatalogDeletionService) {
    fun preview(actor: ActorDto, productId: UUID, variantIds: List<UUID>, includeProduct: Boolean) = service.preview(actor,productId,variantIds,includeProduct)
    fun delete(command: DeleteCatalogCommandDto) = service.delete(command)
}
