package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import com.pharmacy.backend.purchaserequest.dto.PrintPurchaseStatementCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestDetailEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestHeaderEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementLineEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementPrintLogEntity
import com.pharmacy.backend.purchaserequest.mapper.PurchaseRequestEntityMapper
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestDetailRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestHeaderRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementLineRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementPrintLogRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PurchaseStatementService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val headerRepository: PurchaseRequestHeaderRepository,
    private val detailRepository: PurchaseRequestDetailRepository,
    private val statementRepository: PurchaseStatementRepository,
    private val statementLineRepository: PurchaseStatementLineRepository,
    private val printLogRepository: PurchaseStatementPrintLogRepository,
    private val payableAccountRepository: SupplierPayableAccountRepository,
    private val supplierRepository: SupplierRepository,
    private val appUserRepository: AppUserRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val variantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val packUnitRepository: PackUnitRepository,
    private val mapper: PurchaseRequestEntityMapper,
    private val authorizationService: AuthorizationService,
    private val auditEventRepository: AuditEventRepository,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val partyService: TradeStatementPartyService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun getDirectStatement(actor: ActorDto, transactionId: UUID): PurchaseStatementDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        val statement = statementRepository
            .findFirstByTenantIdAndPurchaseTransactionIdOrderByVersionNoDesc(
                actor.tenantId,
                transactionId,
            ) ?: throw BusinessException(ErrorCode.PURCHASE_STATEMENT_NOT_FOUND)
        if (statement.responsibleUserId != actor.userId) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return toDto(statement)
    }

    @Transactional(readOnly = true)
    fun preview(actor: ActorDto, requestId: UUID): PurchaseStatementDto {
        val request = authorizedRequest(actor, requestId)
        val latest = statementRepository.findFirstByTenantIdAndStatementNoOrderByVersionNoDesc(
            actor.tenantId,
            statementNumber(request),
        )
        if (request.status == COMPLETED && latest?.statementStatus == FINAL) {
            return toRequestDto(latest, request)
        }
        val payable = payableAccountRepository.findByTenantIdAndId(
            actor.tenantId,
            request.supplierPayableAccountId,
        ) ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        val snapshot = buildSnapshot(
            request = request,
            details = requestDetails(request),
            transactionId = null,
            transactionDetailsByRequestLine = emptyMap(),
            status = DRAFT,
            version = (latest?.versionNo ?: 0) + 1,
            previousPayable = payable.currentPayableAmountCache,
            currentPayable = payable.currentPayableAmountCache,
            issuedBy = actor.userId,
            statementId = previewId(request.id, request.revisionNo),
        )
        if (latest?.statementStatus == DRAFT && latest.payloadHash == snapshot.statement.payloadHash) {
            return toRequestDto(latest, request)
        }
        return mapper.toDto(snapshot.statement).copy(
            purchaseRequestHeaderId = request.id,
            requestRevisionNoSnapshot = request.revisionNo,
            lines = snapshot.lines.map(mapper::toDto),
        )
    }

    @Transactional
    fun print(command: PrintPurchaseStatementCommandDto): PurchaseStatementDto {
        if (command.outputFormat !in OUTPUT_FORMATS) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val payloadHash = hash(
            listOf(
                command.requestId,
                command.outputFormat,
                command.printReason?.trim().orEmpty(),
            ).joinToString("|"),
        )
        val request = authorizedSupplierRequest(command.actor, command.requestId)
        auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId,
            PRINT_ACTION,
            command.idempotencyKey,
        )?.let { event ->
            val statementId = event.resultReferenceId
            if (event.payloadHash != payloadHash || statementId == null) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            val statement = statementRepository.findByTenantIdAndId(
                command.actor.tenantId,
                statementId,
            ) ?: throw BusinessException(ErrorCode.PURCHASE_STATEMENT_NOT_FOUND)
            return toRequestDto(statement, request)
        }
        val latest = statementRepository
            .findFirstByTenantIdAndStatementNoOrderByVersionNoDesc(
                request.tenantId,
                statementNumber(request),
            ) ?: statementRepository.findByTenantIdAndId(
            request.tenantId,
            previewId(request.id, request.revisionNo),
        )
        val payable = payableAccountRepository.findByTenantIdAndId(
            request.tenantId,
            request.supplierPayableAccountId,
        ) ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        val candidate = buildSnapshot(
            request = request,
            details = requestDetails(request),
            transactionId = null,
            transactionDetailsByRequestLine = emptyMap(),
            status = DRAFT,
            version = (latest?.versionNo ?: 0) + 1,
            previousPayable = payable.currentPayableAmountCache,
            currentPayable = payable.currentPayableAmountCache,
            issuedBy = command.actor.userId,
            statementId = UUID.randomUUID(),
        )
        val statement = if (latest?.statementStatus == FINAL) {
            latest
        } else if (latest?.payloadHash == candidate.statement.payloadHash) {
            latest
        } else {
            jpaInsertRepository.insert(candidate.statement)
            jpaInsertRepository.insertAll(candidate.lines)
            candidate.statement
        }
        val printedAt = clock.instant()
        val documentHash = hash(
            listOf(statement.id, statement.versionNo, statement.totalAmount).joinToString("|"),
        )
        COPY_TYPES.forEach { copyType ->
            jpaInsertRepository.insert(
                PurchaseStatementPrintLogEntity(
                    id = UUID.randomUUID(),
                    tenantId = statement.tenantId,
                    purchaseStatementId = statement.id,
                    copyType = copyType,
                    printSequenceNo = printLogRepository.findMaxSequence(
                        statement.tenantId,
                        statement.id,
                        copyType,
                    ) + 1,
                    outputFormat = command.outputFormat,
                    printedByUserId = command.actor.userId,
                    printedAt = printedAt,
                    printReason = command.printReason?.trim()?.takeIf(String::isNotBlank),
                    documentHash = documentHash,
                ),
            )
        }
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = PRINT_ACTION,
                entityType = "trade_statement",
                entityId = statement.id,
                idempotencyKey = command.idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = statement.id,
                metadata = mapOf("output_format" to command.outputFormat),
            ),
        )
        return toRequestDto(statement, request)
    }

    @Transactional
    fun createFinalStatement(
        request: PurchaseRequestHeaderEntity,
        details: List<PurchaseRequestDetailEntity>,
        purchaseTransactionId: UUID,
        transactionDetailsByRequestLine: Map<UUID, PurchaseTransactionDetailEntity>,
        previousPayable: BigDecimal,
        currentPayable: BigDecimal,
        issuedBy: UUID,
    ): PurchaseStatementEntity {
        val latestVersion = statementRepository
            .findFirstByTenantIdAndStatementNoOrderByVersionNoDesc(
                request.tenantId,
                statementNumber(request),
            )?.versionNo ?: 0
        val snapshot = buildSnapshot(
            request = request,
            details = details,
            transactionId = purchaseTransactionId,
            transactionDetailsByRequestLine = transactionDetailsByRequestLine,
            status = FINAL,
            version = latestVersion + 1,
            previousPayable = previousPayable,
            currentPayable = currentPayable,
            issuedBy = issuedBy,
            statementId = UUID.randomUUID(),
        )
        jpaInsertRepository.insert(snapshot.statement)
        jpaInsertRepository.insertAll(snapshot.lines)
        return snapshot.statement
    }

    @Transactional
    fun createFinalDirectStatement(
        transaction: PurchaseTransactionHeaderEntity,
        details: List<PurchaseTransactionDetailEntity>,
        previousPayable: BigDecimal,
        currentPayable: BigDecimal,
        issuedBy: UUID,
    ): PurchaseStatementEntity {
        val statementNo = "TS-${transaction.purchaseTransactionNo}"
        val latestVersion = statementRepository
            .findFirstByTenantIdAndStatementNoOrderByVersionNoDesc(
                transaction.tenantId,
                statementNo,
            )?.versionNo ?: 0
        val responsible = appUserRepository.findByTenantIdAndId(
            transaction.tenantId,
            transaction.purchaserUserId,
        ) ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val location = transaction.stockLocationId?.let { locationId ->
            stockLocationRepository.findByTenantIdAndId(transaction.tenantId, locationId)
        } ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val seller = partyService.supplier(transaction.tenantId, transaction.supplierId)
        val buyer = if (location.locationType == CENTRAL_WAREHOUSE) {
            partyService.tenant(transaction.tenantId)
        } else {
            partyService.salesRep(transaction.tenantId, location.ownerUserId ?: responsible.id)
        }
        val now = clock.instant()
        val statement = PurchaseStatementEntity(
            id = UUID.randomUUID(),
            tenantId = transaction.tenantId,
            statementNo = statementNo,
            versionNo = latestVersion + 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = 0,
            purchaseTransactionId = transaction.id,
            supplierId = seller.supplierId,
            supplierNameSnapshot = seller.legalName,
            supplierRegistrationNoSnapshot = seller.registrationNo,
            supplierBusinessTypeSnapshot = seller.businessType,
            supplierBusinessItemSnapshot = seller.businessItem,
            supplierRepresentativeNameSnapshot = seller.representativeName,
            supplierAddressSnapshot = seller.address,
            buyerTenantId = buyer.tenantId,
            buyerLegalNameSnapshot = buyer.legalName,
            buyerRegistrationNoSnapshot = buyer.registrationNo,
            buyerBusinessTypeSnapshot = buyer.businessType,
            buyerBusinessItemSnapshot = buyer.businessItem,
            buyerRepresentativeNameSnapshot = buyer.representativeName,
            buyerAddressSnapshot = buyer.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = location.id,
            deliveryLocationNameSnapshot = location.name,
            receiverNameSnapshot = responsible.displayName,
            statementDate = transaction.transactionDate,
            supplyAmount = transaction.purchaseSupplyAmount,
            vatAmount = transaction.purchaseVatAmount,
            totalAmount = transaction.totalAmount,
            previousPayableBalanceSnapshot = previousPayable,
            currentPayableBalanceSnapshot = currentPayable,
            issuedByUserId = issuedBy,
            issuedAt = now,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            sellerPartyType = seller.partyType,
            sellerTenantId = seller.tenantId,
            sellerSalesRepUserId = seller.salesRepUserId,
            buyerPartyType = buyer.partyType,
            buyerAccountId = buyer.accountId,
            buyerSalesRepUserId = buyer.salesRepUserId,
            payloadHash = hash(
                buildList {
                    add(transaction.id.toString())
                    add(transaction.totalAmount.toPlainString())
                    details.forEach { detail ->
                        add(detail.id.toString())
                        add(detail.lineAction)
                        add(detail.purchaseBaseUnitPriceSnapshot.toPlainString())
                        add(detail.signedPurchaseAmount.toPlainString())
                    }
                }.joinToString("|"),
            ),
        )
        val variants = variantRepository.findAllByTenantIdAndIdIn(
            transaction.tenantId,
            details.map { it.productVariantId },
        ).associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            transaction.tenantId,
            variants.values.map { it.productId },
        ).associateBy { it.id }
        val packs = packUnitRepository.findAllByTenantIdAndIdIn(
            transaction.tenantId,
            details.mapNotNull { it.packUnitId },
        ).associateBy { it.id }
        val taxes = InclusiveWonTax.allocate(details.map { it.signedPurchaseAmount }, statement.supplyAmount)
        val lines = details.mapIndexed { index, detail ->
            val variant = variants[detail.productVariantId]
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val product = products[variant.productId]
                ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
            val pack = detail.packUnitId?.let(packs::get)
                ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
            val isReturn = detail.lineAction == RETURN
            PurchaseStatementLineEntity(
                id = UUID.randomUUID(),
                tenantId = transaction.tenantId,
                purchaseStatementId = statement.id,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = null,
                purchaseTransactionDetailId = detail.id,
                productCodeSnapshot = (product.code ?: variant.sku),
                productNameSnapshot = product.name,
                variantNameSnapshot = variant.displayName,
                enteredQuantitySnapshot = detail.packCount ?: detail.purchasedBaseQuantity,
                packUnitNameSnapshot = pack.name,
                packUnitCodeSnapshot = detail.chargeableUnitCodeSnapshot,
                baseUnitsPerPackSnapshot = detail.conversionQuantitySnapshot,
                quantityBase = if (isReturn) {
                    -detail.purchasedBaseQuantity
                } else {
                    detail.purchasedBaseQuantity
                },
                baseUnitCodeSnapshot = variant.baseUnit,
                baseUnitPriceSnapshot = detail.purchaseBaseUnitPriceSnapshot,
                packUnitPriceSnapshot = detail.purchaseBaseUnitPriceSnapshot
                    .multiply(detail.conversionQuantitySnapshot.toBigDecimal()),
                lineAmount = detail.signedPurchaseAmount,
                lineSupplyAmount = taxes[index].supply,
                lineVatAmount = taxes[index].vat,
                packInputDescriptionSnapshot = "${detail.packCount ?: detail.purchasedBaseQuantity}${detail.chargeableUnitCodeSnapshot}",
                promotionMemoSnapshot = if (isReturn) {
                    listOfNotNull("반품", detail.returnReasonCode, detail.returnMemo)
                        .joinToString(" · ")
                } else {
                    detail.promotionMemo
                },
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = product.productNameAbbr,
                specificationSnapshot = variant.specificationText,
            )
        }
        jpaInsertRepository.insert(statement)
        jpaInsertRepository.insertAll(lines)
        return statement
    }

    private fun buildSnapshot(
        request: PurchaseRequestHeaderEntity,
        details: List<PurchaseRequestDetailEntity>,
        transactionId: UUID?,
        transactionDetailsByRequestLine: Map<UUID, PurchaseTransactionDetailEntity>,
        status: String,
        version: Int,
        previousPayable: BigDecimal,
        currentPayable: BigDecimal,
        issuedBy: UUID,
        statementId: UUID,
    ): StatementSnapshot {
        val responsible = appUserRepository.findByTenantIdAndId(
            request.tenantId,
            request.requesterUserId,
        ) ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val location = stockLocationRepository.findByTenantIdAndId(
            request.tenantId,
            request.destinationStockLocationId,
        ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val seller = partyService.supplier(request.tenantId, request.supplierId)
        val buyer = if (location.locationType == CENTRAL_WAREHOUSE) {
            partyService.tenant(request.tenantId)
        } else {
            partyService.salesRep(request.tenantId, location.ownerUserId ?: responsible.id)
        }
        val now = clock.instant()
        val confirmedTotal = details.fold(ZERO) { total, detail ->
            total + detail.signedFinalPurchaseAmount
        }
        val statement = PurchaseStatementEntity(
            id = statementId,
            tenantId = request.tenantId,
            statementNo = statementNumber(request),
            versionNo = version,
            statementStatus = status,
            purchaseRequestHeaderId = request.id,
            requestRevisionNoSnapshot = request.revisionNo,
            purchaseTransactionId = transactionId,
            supplierId = seller.supplierId,
            supplierNameSnapshot = seller.legalName,
            supplierRegistrationNoSnapshot = seller.registrationNo,
            supplierBusinessTypeSnapshot = seller.businessType,
            supplierBusinessItemSnapshot = seller.businessItem,
            supplierRepresentativeNameSnapshot = seller.representativeName,
            supplierAddressSnapshot = seller.address,
            buyerTenantId = buyer.tenantId,
            buyerLegalNameSnapshot = buyer.legalName,
            buyerRegistrationNoSnapshot = buyer.registrationNo,
            buyerBusinessTypeSnapshot = buyer.businessType,
            buyerBusinessItemSnapshot = buyer.businessItem,
            buyerRepresentativeNameSnapshot = buyer.representativeName,
            buyerAddressSnapshot = buyer.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = location.id,
            deliveryLocationNameSnapshot = location.name,
            receiverNameSnapshot = responsible.displayName,
            statementDate = businessDate(request.tenantId),
            supplyAmount = InclusiveWonTax.split(confirmedTotal).supply,
            vatAmount = InclusiveWonTax.split(confirmedTotal).vat,
            totalAmount = confirmedTotal,
            previousPayableBalanceSnapshot = previousPayable,
            currentPayableBalanceSnapshot = currentPayable,
            issuedByUserId = issuedBy,
            issuedAt = now,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            sellerPartyType = seller.partyType,
            sellerTenantId = seller.tenantId,
            sellerSalesRepUserId = seller.salesRepUserId,
            buyerPartyType = buyer.partyType,
            buyerAccountId = buyer.accountId,
            buyerSalesRepUserId = buyer.salesRepUserId,
            payloadHash = hash(
                buildList {
                    add(request.id.toString())
                    add(request.revisionNo.toString())
                    add(status)
                    add(confirmedTotal.toPlainString())
                    details.forEach { detail ->
                        add(detail.id.toString())
                        add(detail.confirmedPurchaseBaseUnitPriceSnapshot.toPlainString())
                        add(detail.confirmedPurchaseAmount.toPlainString())
                        add(detail.lineAction)
                    }
                }.joinToString("|"),
            ),
        )
        val variants = variantRepository.findAllByTenantIdAndIdIn(
            request.tenantId,
            details.map { it.productVariantId },
        ).associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            request.tenantId,
            variants.values.map { it.productId },
        ).associateBy { it.id }
        val packs = packUnitRepository.findAllByTenantIdAndIdIn(
            request.tenantId,
            details.flatMap {
                listOfNotNull(it.chargeableProductPackUnitId, it.bonusProductPackUnitId)
            },
        ).associateBy { it.id }
        val taxes = InclusiveWonTax.allocate(details.flatMap { detail ->
            if (detail.bonusEnteredQuantity > 0) listOf(detail.signedFinalPurchaseAmount, ZERO)
            else listOf(detail.signedFinalPurchaseAmount)
        }, statement.supplyAmount)
        var lineNo = 0
        val lines = details.flatMap { detail ->
            val variant = variants[detail.productVariantId]
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val product = products[variant.productId]
                ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
            val transactionDetailId = transactionDetailsByRequestLine[detail.id]?.id
            val chargeablePack = packs[detail.chargeableProductPackUnitId]
                ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
            val result = mutableListOf(
                PurchaseStatementLineEntity(
                    id = UUID.randomUUID(),
                    tenantId = request.tenantId,
                    purchaseStatementId = statement.id,
                    lineNo = ++lineNo,
                    lineType = CHARGEABLE,
                    purchaseRequestDetailId = detail.id,
                    purchaseTransactionDetailId = transactionDetailId,
                    productCodeSnapshot = (product.code ?: variant.sku),
                    productNameSnapshot = product.name,
                    variantNameSnapshot = variant.displayName,
                    enteredQuantitySnapshot = detail.chargeableEnteredQuantity,
                    packUnitNameSnapshot = chargeablePack.name,
                    packUnitCodeSnapshot = detail.chargeableUnitCodeSnapshot,
                    baseUnitsPerPackSnapshot = detail.chargeableBaseUnitsPerUnitSnapshot,
                    quantityBase = if (detail.lineAction == RETURN) {
                        -detail.chargeableBaseQuantity
                    } else {
                        detail.chargeableBaseQuantity
                    },
                    baseUnitCodeSnapshot = variant.baseUnit,
                    baseUnitPriceSnapshot = detail.confirmedPurchaseBaseUnitPriceSnapshot,
                    packUnitPriceSnapshot = detail.confirmedPurchaseBaseUnitPriceSnapshot
                        .multiply(detail.chargeableBaseUnitsPerUnitSnapshot.toBigDecimal()),
                    lineAmount = detail.signedFinalPurchaseAmount,
                    lineSupplyAmount = taxes[lineNo - 1].supply,
                    lineVatAmount = taxes[lineNo - 1].vat,
                    packInputDescriptionSnapshot = "${detail.chargeableEnteredQuantity}${detail.chargeableUnitCodeSnapshot}",
                    promotionMemoSnapshot = if (detail.lineAction == RETURN) {
                        listOfNotNull(
                            "반품",
                            detail.lineReturnReasonCode,
                            detail.lineReturnMemo,
                        ).joinToString(" · ")
                    } else {
                        detail.promotionMemo
                    },
                    productId = product.id,
                    productVariantId = variant.id,
                    productNameAbbrSnapshot = product.productNameAbbr,
                    specificationSnapshot = variant.specificationText,
                ),
            )
            if (detail.bonusEnteredQuantity > 0) {
                val bonusPack = detail.bonusProductPackUnitId?.let(packs::get)
                    ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
                result += PurchaseStatementLineEntity(
                    id = UUID.randomUUID(),
                    tenantId = request.tenantId,
                    purchaseStatementId = statement.id,
                    lineNo = ++lineNo,
                    lineType = BONUS,
                    purchaseRequestDetailId = detail.id,
                    purchaseTransactionDetailId = transactionDetailId,
                    productCodeSnapshot = (product.code ?: variant.sku),
                    productNameSnapshot = product.name,
                    variantNameSnapshot = variant.displayName,
                    enteredQuantitySnapshot = detail.bonusEnteredQuantity,
                    packUnitNameSnapshot = bonusPack.name,
                    packUnitCodeSnapshot = detail.bonusUnitCodeSnapshot ?: bonusPack.name,
                    baseUnitsPerPackSnapshot = detail.bonusBaseUnitsPerUnitSnapshot
                        ?: bonusPack.conversionQuantity,
                    quantityBase = detail.bonusBaseQuantity,
                    baseUnitCodeSnapshot = variant.baseUnit,
                    baseUnitPriceSnapshot = ZERO,
                    packUnitPriceSnapshot = ZERO,
                    lineAmount = ZERO,
                    lineSupplyAmount = taxes[lineNo - 1].supply,
                    lineVatAmount = taxes[lineNo - 1].vat,
                    packInputDescriptionSnapshot = "${detail.bonusEnteredQuantity}${detail.bonusUnitCodeSnapshot ?: bonusPack.name}",
                    promotionMemoSnapshot = detail.promotionMemo,
                    productId = product.id,
                    productVariantId = variant.id,
                    productNameAbbrSnapshot = product.productNameAbbr,
                    specificationSnapshot = variant.specificationText,
                )
            }
            result
        }
        return StatementSnapshot(statement, lines)
    }

    private fun authorizedRequest(actor: ActorDto, requestId: UUID): PurchaseRequestHeaderEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val request = headerRepository.findByTenantIdAndId(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_NOT_FOUND)
        if (AuthorizationService.ADMIN_ROLE in actor.roles) return request
        if (actor.role == AuthorizationService.SALES_REP_ROLE) {
            if (request.requesterUserId != actor.userId) throw BusinessException(ErrorCode.ACCESS_DENIED)
            return request
        }
        return requireSupplierScope(actor, request)
    }

    private fun authorizedSupplierRequest(
        actor: ActorDto,
        requestId: UUID,
    ): PurchaseRequestHeaderEntity {
        authorizationService.requireAnyRole(actor, AuthorizationService.SUPPLIER_ROLE)
        val request = headerRepository.findByTenantIdAndId(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_NOT_FOUND)
        return requireSupplierScope(actor, request)
    }

    private fun requireSupplierScope(
        actor: ActorDto,
        request: PurchaseRequestHeaderEntity,
    ): PurchaseRequestHeaderEntity {
        val user = appUserRepository.findByTenantIdAndId(actor.tenantId, actor.userId)
            ?.takeIf { it.status == ACTIVE }
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val supplierId = user.supplierId
            ?: supplierRepository.findByTenantIdAndSupplierUserId(actor.tenantId, actor.userId)?.id
        if (supplierId != request.supplierId || request.status !in SUPPLIER_VISIBLE_STATUSES) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return request
    }

    private fun requestDetails(request: PurchaseRequestHeaderEntity) = detailRepository
        .findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(
            request.tenantId,
            request.id,
        )

    private fun toDto(statement: PurchaseStatementEntity): PurchaseStatementDto =
        mapper.toDto(statement).copy(
            lines = statementLineRepository
                .findAllByTenantIdAndPurchaseStatementIdOrderByLineNoAsc(
                    statement.tenantId,
                    statement.id,
                ).map(mapper::toDto),
        )

    private fun toRequestDto(
        statement: PurchaseStatementEntity,
        request: PurchaseRequestHeaderEntity,
    ): PurchaseStatementDto = toDto(statement).copy(
        purchaseRequestHeaderId = request.id,
        requestRevisionNoSnapshot = request.revisionNo,
    )

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun statementNumber(request: PurchaseRequestHeaderEntity): String =
        "TS-${request.requestNo}"

    private fun previewId(requestId: UUID, revision: Int): UUID = UUID.nameUUIDFromBytes(
        "$requestId:$revision:statement-preview".toByteArray(StandardCharsets.UTF_8),
    )

    private fun joinAddress(vararg parts: String?): String? = parts
        .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
        .joinToString(" ")
        .takeIf(String::isNotBlank)

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private data class StatementSnapshot(
        val statement: PurchaseStatementEntity,
        val lines: List<PurchaseStatementLineEntity>,
    )

    private companion object {
        val ZERO: BigDecimal = BigDecimal.ZERO.setScale(0)
        const val ACTIVE = "active"
        const val DRAFT = "draft"
        const val FINAL = "final"
        const val COMPLETED = "completed"
        const val CHARGEABLE = "chargeable"
        const val BONUS = "bonus"
        const val RETURN = "return"
        const val CENTRAL_WAREHOUSE = "central_warehouse"
        val OUTPUT_FORMATS = setOf("pdf", "print")
        val COPY_TYPES = listOf("recipient", "supplier_retained")
        val SUPPLIER_VISIBLE_STATUSES = setOf(
            "submitted",
            "supplier_reviewing",
            "returned",
            "completed",
        )
        val PRINT_ACTION = BusinessAuditAction.PURCHASE_STATEMENT_PRINTED.code
    }
}
