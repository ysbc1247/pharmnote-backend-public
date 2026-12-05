package com.pharmacy.backend.supplier.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.supplier.dto.CreateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.CreateSupplierProductPriceCommandDto
import com.pharmacy.backend.supplier.dto.SupplierDto
import com.pharmacy.backend.supplier.dto.SupplierProductMappingDto
import com.pharmacy.backend.supplier.dto.SupplierProductPriceDto
import com.pharmacy.backend.supplier.dto.UpdateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.UpsertSupplierProductCommandDto
import com.pharmacy.backend.supplier.service.SupplierService
import java.util.UUID
import java.math.BigDecimal
import java.time.LocalDate
import org.springframework.stereotype.Component

@Component
class SupplierFacade(
    private val supplierService: SupplierService,
) {
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
        courierDirectOnly: Boolean = false,
    ): PageResultDto<SupplierDto> =
        supplierService.list(actor, query, courierDirectOnly)

    fun get(actor: ActorDto, supplierId: UUID): SupplierDto =
        supplierService.get(actor, supplierId)

    fun create(command: CreateSupplierCommandDto): SupplierDto =
        supplierService.create(command)

    fun update(command: UpdateSupplierCommandDto): SupplierDto =
        supplierService.update(command)

    fun changeStatus(
        actor: ActorDto,
        supplierId: UUID,
        status: String,
        versionToken: Long,
        changeReason: String,
    ): SupplierDto = supplierService.changeStatus(actor, supplierId, status, versionToken, changeReason)

    fun changeCourierCapability(
        actor: ActorDto,
        supplierId: UUID,
        enabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierDto = supplierService.changeCourierCapability(
        actor,
        supplierId,
        enabled,
        changeReason,
        versionToken,
    )

    fun changeWarehouseReceiptCapability(
        actor: ActorDto,
        supplierId: UUID,
        enabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierDto = supplierService.changeWarehouseReceiptCapability(
        actor,
        supplierId,
        enabled,
        changeReason,
        versionToken,
    )

    fun changePurchaseCapabilities(
        actor: ActorDto,
        supplierId: UUID,
        supplierRequestEnabled: Boolean,
        directPurchaseEnabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierDto = supplierService.changePurchaseCapabilities(
        actor,
        supplierId,
        supplierRequestEnabled,
        directPurchaseEnabled,
        changeReason,
        versionToken,
    )

    fun listProducts(actor: ActorDto, supplierId: UUID): List<SupplierProductMappingDto> =
        supplierService.listProducts(actor, supplierId)

    fun getProduct(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
    ): SupplierProductMappingDto = supplierService.getProduct(actor, supplierId, mappingId)

    fun createProduct(command: UpsertSupplierProductCommandDto): SupplierProductMappingDto =
        supplierService.createProduct(command)

    fun updateProduct(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        supplierProductCode: String?,
        supplierProductName: String?,
        courierDirectEnabled: Boolean,
        status: String,
        versionToken: Long,
        changeReason: String,
    ): SupplierProductMappingDto = supplierService.updateProduct(
        actor,
        supplierId,
        mappingId,
        supplierProductCode,
        supplierProductName,
        courierDirectEnabled,
        status,
        versionToken,
        changeReason,
    )

    fun reactivateProduct(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        changeReason: String,
        versionToken: Long,
    ): SupplierProductMappingDto = supplierService.reactivateProduct(
        actor,
        supplierId,
        mappingId,
        changeReason,
        versionToken,
    )

    fun changeProductCourierEligibility(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        enabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierProductMappingDto = supplierService.changeProductCourierEligibility(
        actor,
        supplierId,
        mappingId,
        enabled,
        changeReason,
        versionToken,
    )

    fun upsertProduct(
        command: UpsertSupplierProductCommandDto,
    ): SupplierProductMappingDto = supplierService.upsertProduct(command)

    fun listPrices(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
    ): List<SupplierProductPriceDto> =
        supplierService.listPrices(actor, supplierId, mappingId)

    fun changePrice(
        command: CreateSupplierProductPriceCommandDto,
    ): SupplierProductPriceDto = supplierService.changePrice(command)

    fun schedulePrice(
        command: CreateSupplierProductPriceCommandDto,
    ): SupplierProductPriceDto = supplierService.schedulePrice(command)

    fun getCurrentPrice(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
    ): SupplierProductPriceDto = supplierService.getCurrentPrice(
        actor,
        supplierId,
        mappingId,
    )

    fun getPrice(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        priceId: UUID,
    ): SupplierProductPriceDto = supplierService.getPrice(
        actor,
        supplierId,
        mappingId,
        priceId,
    )

    fun updateFuturePrice(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        priceId: UUID,
        purchaseBaseUnitPrice: BigDecimal,
        effectiveFrom: LocalDate,
        changeReason: String,
    ): SupplierProductPriceDto = supplierService.updateFuturePrice(
        actor,
        supplierId,
        mappingId,
        priceId,
        purchaseBaseUnitPrice,
        effectiveFrom,
        changeReason,
    )
}
