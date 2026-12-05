package com.pharmacy.backend.supplier.facade

import com.pharmacy.backend.supplier.dto.BulkCreateSuppliersCommandDto
import com.pharmacy.backend.supplier.dto.BulkCreateSuppliersResultDto
import com.pharmacy.backend.supplier.service.SupplierBulkService
import org.springframework.stereotype.Component

@Component
class SupplierBulkFacade(
    private val supplierBulkService: SupplierBulkService,
) {
    fun create(command: BulkCreateSuppliersCommandDto): BulkCreateSuppliersResultDto =
        supplierBulkService.create(command)
}
