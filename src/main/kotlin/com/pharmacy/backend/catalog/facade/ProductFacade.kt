package com.pharmacy.backend.catalog.facade

import com.pharmacy.backend.catalog.dto.CreatePackUnitCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPriceCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPricePeriodCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.PackUnitDto
import com.pharmacy.backend.catalog.dto.PackUnitChangePreviewDto
import com.pharmacy.backend.catalog.dto.ProductActivationPreviewDto
import com.pharmacy.backend.catalog.dto.ProductDto
import com.pharmacy.backend.catalog.dto.ProductPriceDto
import com.pharmacy.backend.catalog.dto.ProductVariantDto
import com.pharmacy.backend.catalog.dto.UpdateProductCommandDto
import com.pharmacy.backend.catalog.dto.UpdateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.UpdatePackUnitCommandDto
import com.pharmacy.backend.catalog.service.ProductService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID
import java.math.BigDecimal
import java.time.LocalDate
import org.springframework.stereotype.Component

@Component
class ProductFacade(
    private val productService: ProductService,
) {
    fun list(actor: ActorDto, query: PageQueryDto): PageResultDto<ProductDto> =
        productService.list(actor, query)

    fun get(actor: ActorDto, productId: UUID): ProductDto =
        productService.get(actor, productId)

    fun searchDisplay(actor: ActorDto, search: String?, size: Int, page: Int = 0) =
        productService.searchDisplay(actor, search, size, page)

    fun create(command: CreateProductCommandDto): ProductDto =
        productService.create(command)

    fun update(command: UpdateProductCommandDto): ProductDto =
        productService.update(command)

    fun listVariants(actor: ActorDto, productId: UUID): List<ProductVariantDto> =
        productService.listVariants(actor, productId)

    fun getVariant(actor: ActorDto, productId: UUID, variantId: UUID): ProductVariantDto =
        productService.getVariant(actor, productId, variantId)

    fun listPackUnits(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
    ): List<PackUnitDto> = productService.listPackUnits(actor, productId, variantId)

    fun getPackUnit(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        packUnitId: UUID,
    ): PackUnitDto = productService.getPackUnit(actor, productId, variantId, packUnitId)

    fun previewActivation(
        actor: ActorDto,
        productId: UUID,
        requestedStatus: String,
    ): ProductActivationPreviewDto =
        productService.previewActivation(actor, productId, requestedStatus)

    fun changeActivation(
        actor: ActorDto,
        productId: UUID,
        status: String,
        changeReason: String,
        versionToken: Long,
    ): ProductDto = productService.changeActivation(actor, productId, status, changeReason, versionToken)

    fun changeVariantStatus(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        status: String,
        changeReason: String,
        versionToken: Long,
    ): ProductVariantDto = productService.changeVariantStatus(
        actor,
        productId,
        variantId,
        status,
        changeReason,
        versionToken,
    )

    fun previewPackUnitChange(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        packUnitId: UUID,
        conversionQuantity: Int,
    ): PackUnitChangePreviewDto = productService.previewPackUnitChange(
        actor,
        productId,
        variantId,
        packUnitId,
        conversionQuantity,
    )

    fun changePackUnitConversion(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        packUnitId: UUID,
        conversionQuantity: Int,
        changeReason: String,
        versionToken: Long,
    ): PackUnitDto = productService.changePackUnitConversion(
        actor,
        productId,
        variantId,
        packUnitId,
        conversionQuantity,
        changeReason,
        versionToken,
    )

    fun addVariant(command: CreateProductVariantCommandDto): ProductVariantDto =
        productService.addVariant(command)

    fun addPackUnit(command: CreatePackUnitCommandDto): PackUnitDto =
        productService.addPackUnit(command)

    fun updateVariant(command: UpdateProductVariantCommandDto): ProductVariantDto =
        productService.updateVariant(command)

    fun updatePackUnit(command: UpdatePackUnitCommandDto): PackUnitDto =
        productService.updatePackUnit(command)

    fun listPrices(actor: ActorDto, productId: UUID): List<ProductPriceDto> =
        productService.listPrices(actor, productId)

    fun changePrice(command: CreateProductPriceCommandDto): ProductPriceDto =
        productService.changePrice(command)

    fun createPricePeriod(command: CreateProductPricePeriodCommandDto): List<ProductPriceDto> =
        productService.createPricePeriod(command)

    fun schedulePrice(command: CreateProductPriceCommandDto): ProductPriceDto =
        productService.schedulePrice(command)

    fun getCurrentPrice(
        actor: ActorDto,
        productId: UUID,
        priceType: String,
    ): ProductPriceDto = productService.getCurrentPrice(actor, productId, priceType)

    fun getPrice(actor: ActorDto, productId: UUID, priceId: UUID): ProductPriceDto =
        productService.getPrice(actor, productId, priceId)

    fun updateFuturePrice(
        actor: ActorDto,
        productId: UUID,
        priceId: UUID,
        unitPrice: BigDecimal,
        effectiveFrom: LocalDate,
        changeReason: String,
    ): ProductPriceDto = productService.updateFuturePrice(
        actor,
        productId,
        priceId,
        unitPrice,
        effectiveFrom,
        changeReason,
    )
}
