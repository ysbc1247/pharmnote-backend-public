package com.pharmacy.backend.catalog.service

import com.pharmacy.backend.catalog.dto.BulkCatalogProductCommandDto
import com.pharmacy.backend.catalog.dto.BulkCatalogPackUnitCommandDto
import com.pharmacy.backend.catalog.dto.BulkCatalogVariantCommandDto
import com.pharmacy.backend.catalog.dto.BulkCreateCatalogCommandDto
import com.pharmacy.backend.catalog.dto.BulkCreateCatalogResultDto
import com.pharmacy.backend.catalog.dto.CreatePackUnitCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPriceCommandDto
import com.pharmacy.backend.catalog.dto.ProductDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import tools.jackson.databind.ObjectMapper
import java.security.MessageDigest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CatalogBulkService(
    private val productService: ProductService,
    private val productFamilyService: ProductFamilyService,
    private val authorizationService: AuthorizationService,
    private val productManagementAuthorization: com.pharmacy.backend.common.security.ProductManagementAuthorizationService,
    private val auditEventRepository: AuditEventRepository,
    private val securityAuditService: SecurityAuditService,
    private val objectMapper: ObjectMapper,
) {
    @Transactional
    fun create(command: BulkCreateCatalogCommandDto): BulkCreateCatalogResultDto {
        productManagementAuthorization.requireManage(command.actor)
        val payloadHash = MessageDigest.getInstance("SHA-256")
            .digest(objectMapper.writeValueAsBytes(listOf(command.changeReason, command.families, command.independentProducts)))
            .joinToString("") { "%02x".format(it) }
        command.idempotencyKey?.let { key ->
            if (key.isBlank()) throw BusinessException(ErrorCode.VALIDATION_FAILED)
            auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, BULK_ACTION, key)
            auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(command.actor.tenantId, BULK_ACTION, key)?.let { existing ->
                if (existing.actorUserId != command.actor.userId || existing.payloadHash != payloadHash) {
                    throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                }
                return objectMapper.readValue(existing.metadata.getValue("result"), BulkCreateCatalogResultDto::class.java)
            }
        }
        val allInputs = command.families.flatMap { it.products } + command.independentProducts
        validate(command, allInputs)
        val products = mutableListOf<Pair<String, ProductDto>>()
        val families = command.families.map { familyInput ->
            val children = familyInput.products.mapIndexed { index, productInput ->
                val product = createProduct(command, productInput)
                products += productInput.clientKey to product
                product.id to index
            }
            val family = productFamilyService.create(
                actor = command.actor,
                familyCode = familyInput.familyCode,
                name = familyInput.name,
                categoryId = familyInput.categoryId,
                displayOrder = familyInput.displayOrder,
                memo = familyInput.memo,
                active = familyInput.active,
                products = children,
            )
            familyInput.clientKey to family
        }
        command.independentProducts.forEach { productInput ->
            val product = createProduct(command, productInput)
            productInput.existingFamilyId?.let { familyId ->
                productFamilyService.appendChildren(command.actor, familyId, listOf(product.id), command.changeReason)
            }
            products += productInput.clientKey to productService.get(command.actor, product.id)
        }
        val result = BulkCreateCatalogResultDto(
            families = families,
            products = products.map { (key, product) -> key to productService.get(command.actor, product.id) },
            createdVariantCount = allInputs.sumOf { it.variants.size },
            createdPackUnitCount = allInputs.sumOf { product ->
                product.variants.sumOf { variant -> normalizedPacks(variant).size }
            },
        )
        command.idempotencyKey?.let { key ->
            securityAuditService.record(SecurityAuditCommandDto(
                tenantId = command.actor.tenantId, actorUserId = command.actor.userId,
                action = BULK_ACTION, entityType = "catalog_batch", entityId = null,
                metadata = mapOf("result" to objectMapper.writeValueAsString(result)),
                idempotencyKey = key, payloadHash = payloadHash,
            ))
        }
        return result
    }

    private fun createProduct(
        command: BulkCreateCatalogCommandDto,
        input: BulkCatalogProductCommandDto,
    ): ProductDto {
        val units = input.variants.map { it.baseUnit.trim().uppercase() }.distinct()
        if (units.size != 1 || units.single().isBlank()) throw BusinessException(ErrorCode.PRODUCT_BASE_UNIT_IMMUTABLE)
        val product = productService.create(
            CreateProductCommandDto(
                actor = command.actor,
                code = input.code,
                name = input.name,
                productNameAbbr = input.productNameAbbr,
                categoryId = input.categoryId,
                productFamilyId = null,
                familyDisplayOrder = null,
                defaultSalePrice = input.defaultSalePrice,
                priceChangeReason = command.changeReason,
                baseUnitCode = units.single(),
            ),
        )
        val effectiveFrom = productService.listPrices(command.actor, product.id).first { it.priceType == "default_sale" }.effectiveFrom
        listOf("dispatch" to input.dispatchUnitPrice, "recommended_retail" to input.recommendedRetailUnitPrice)
            .forEach { (type, price) -> price?.let {
                productService.changePrice(CreateProductPriceCommandDto(command.actor, product.id, it, type, effectiveFrom, command.changeReason))
            } }
        input.variants.forEach { variantInput ->
            val variant = productService.addVariant(
                CreateProductVariantCommandDto(
                    actor = command.actor,
                    productId = product.id,
                    sku = variantInput.sku,
                    variantCode = variantInput.variantCode,
                    variantName = variantInput.variantName,
                    displayName = variantInput.displayName,
                    specificationText = variantInput.specificationText,
                    barcode = variantInput.barcode,
                    baseUnit = variantInput.baseUnit,
                    salesIncrementQuantity = variantInput.salesIncrementQuantity,
                    sizeOption = variantInput.sizeOption,
                ),
            )
            normalizedPacks(variantInput).forEach { packInput ->
                productService.addPackUnit(
                    CreatePackUnitCommandDto(
                        actor = command.actor,
                        productId = product.id,
                        productVariantId = variant.id,
                        name = packInput.name,
                        conversionQuantity = packInput.conversionQuantity,
                        defaultPurchase = packInput.defaultPurchase,
                        purchaseEnabled = packInput.purchaseEnabled,
                    ),
                )
            }
        }
        return if (input.activate) {
            val activationVersion = productService.get(command.actor, product.id).versionToken
            productService.changeActivation(
                actor = command.actor,
                productId = product.id,
                status = ACTIVE_STATUS,
                changeReason = command.changeReason,
                versionToken = activationVersion,
            )
        } else {
            productService.get(command.actor, product.id)
        }
    }

    private fun normalizedPacks(input: BulkCatalogVariantCommandDto) = buildList {
        val hasDefault = input.packUnits.any { it.defaultPurchase }
        if (input.packUnits.none { it.conversionQuantity == 1 }) {
            add(
                BulkCatalogPackUnitCommandDto(
                    name = "${input.baseUnit.trim()} 기본 단위",
                    conversionQuantity = 1,
                    defaultPurchase = !hasDefault,
                ),
            )
        }
        addAll(input.packUnits)
    }

    private fun validate(
        command: BulkCreateCatalogCommandDto,
        allInputs: List<BulkCatalogProductCommandDto>,
    ) {
        if (allInputs.isEmpty() || allInputs.size > MAX_PRODUCTS) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (command.families.flatMap { it.products }.any { it.existingFamilyId != null }
            || allInputs.any { (it.dispatchUnitPrice == null) != (it.recommendedRetailUnitPrice == null) }) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val clientKeys = command.families.map { it.clientKey } + allInputs.map { it.clientKey }
        if (clientKeys.any { it.isBlank() } || clientKeys.distinct().size != clientKeys.size) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (allInputs.sumOf { it.variants.size } > MAX_VARIANTS) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (allInputs.any { it.variants.isEmpty() }) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (allInputs.any { product ->
                product.variants.any { variant ->
                    val conversions = variant.packUnits.map { it.conversionQuantity }
                    conversions.distinct().size != conversions.size ||
                        variant.packUnits.count { it.defaultPurchase } > 1 ||
                        variant.packUnits.any { it.defaultPurchase && !it.purchaseEnabled }
                }
            }
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private companion object {
        const val ACTIVE_STATUS = "active"
        const val MAX_PRODUCTS = 50
        const val MAX_VARIANTS = 500
        const val BULK_ACTION = "catalog.bulk_created"
    }
}
