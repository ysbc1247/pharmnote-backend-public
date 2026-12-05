package com.pharmacy.backend.catalog.facade

import com.pharmacy.backend.catalog.dto.BulkCreateCatalogCommandDto
import com.pharmacy.backend.catalog.dto.BulkCreateCatalogResultDto
import com.pharmacy.backend.catalog.service.CatalogBulkService
import org.springframework.stereotype.Component

@Component
class CatalogBulkFacade(
    private val catalogBulkService: CatalogBulkService,
) {
    fun create(command: BulkCreateCatalogCommandDto): BulkCreateCatalogResultDto =
        catalogBulkService.create(command)
}
