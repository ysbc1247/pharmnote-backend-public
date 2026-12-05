package com.pharmacy.backend.supplier.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.supplier.dto.BulkCreateSuppliersCommandDto
import com.pharmacy.backend.supplier.dto.BulkCreateSuppliersResultDto
import com.pharmacy.backend.supplier.dto.CreateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.CreateSupplierProductPriceCommandDto
import com.pharmacy.backend.supplier.dto.UpsertSupplierProductCommandDto
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SupplierBulkService(
    private val supplierService: SupplierService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional
    fun create(command: BulkCreateSuppliersCommandDto): BulkCreateSuppliersResultDto {
        validate(command)
        var priceCount = 0
        val suppliers = command.suppliers.map { input ->
            val supplier = supplierService.create(
                CreateSupplierCommandDto(
                    actor = command.actor,
                    code = input.code,
                    name = input.name,
                    businessRegistrationNumber = input.businessRegistrationNumber,
                    contactName = input.contactName,
                    phone = input.phone,
                    email = input.email,
                    address = input.address,
                    courierDirectEnabled = input.courierDirectEnabled,
                    notes = input.notes,
                    supplierUserId = input.supplierUserId,
                ),
            )
            input.products.forEach { productInput ->
                val mapping = supplierService.createProduct(
                    UpsertSupplierProductCommandDto(
                        actor = command.actor,
                        supplierId = supplier.id,
                        productId = productInput.productId,
                        supplierProductCode = productInput.supplierProductCode,
                        supplierProductName = productInput.supplierProductName,
                        courierDirectEnabled = productInput.courierDirectEnabled,
                        status = ACTIVE_STATUS,
                    ),
                )
                productInput.purchaseBaseUnitPrice?.let { price ->
                    supplierService.changePrice(
                        CreateSupplierProductPriceCommandDto(
                            actor = command.actor,
                            supplierId = supplier.id,
                            mappingId = mapping.id,
                            purchaseBaseUnitPrice = price,
                            effectiveFrom = productInput.priceEffectiveFrom ?: today(command),
                            effectiveTo = null,
                            changeReason = command.changeReason,
                        ),
                    )
                    priceCount += 1
                }
            }
            input.clientKey to supplierService.get(command.actor, supplier.id)
        }
        return BulkCreateSuppliersResultDto(
            suppliers = suppliers,
            createdMappingCount = command.suppliers.sumOf { it.products.size },
            createdPriceCount = priceCount,
        )
    }

    private fun validate(command: BulkCreateSuppliersCommandDto) {
        val keys = command.suppliers.map { it.clientKey.trim() }
        val codes = command.suppliers.map { it.code.trim() }
        if (keys.distinct().size != keys.size || codes.distinct().size != codes.size) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (command.suppliers.any { supplier ->
                val productIds = supplier.products.map { it.productId }
                productIds.distinct().size != productIds.size ||
                    supplier.products.any {
                        it.purchaseBaseUnitPrice == null && it.priceEffectiveFrom != null
                    }
            }
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun today(command: BulkCreateSuppliersCommandDto): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(command.actor.tenantId).timezone)),
    )

    private companion object {
        const val ACTIVE_STATUS = "active"
    }
}
