package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.courier.repository.CourierRequestDetailRepository
import com.pharmacy.backend.courier.service.CourierCompletionPricingService
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementLineDto
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CourierStatementPreviewService(
    private val statements: CourierTradeStatementService,
    private val details: CourierRequestDetailRepository,
    private val pricingService: CourierCompletionPricingService,
    private val products: ProductRepository,
    private val users: AppUserRepository,
    private val accounts: AccountRepository,
    private val parties: TradeStatementPartyService,
    private val tenants: TenantService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun preview(actor: ActorDto, requestId: UUID): List<PurchaseStatementDto> {
        val request = statements.authorizedRequest(actor, requestId)
        if (request.status !in setOf("requested", "in_review")) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val lines = details.findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(actor.tenantId, requestId).filter { it.active }
        if (lines.isEmpty() || lines.size > 100) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val now = clock.instant()
        val date = LocalDate.ofInstant(now, ZoneId.of(tenants.getActiveTenant(actor.tenantId).timezone))
        val pricing = pricingService.load(actor.tenantId, lines, date)
        val productMap = pricing.variants.values.map { it.productId }.distinct().chunked(100)
            .flatMap { products.findAllByTenantIdAndIdIn(actor.tenantId, it) }.associateBy { it.id }
        val responsible = users.findByTenantIdAndId(actor.tenantId, request.salesRepUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val account = accounts.findByTenantIdAndId(actor.tenantId, request.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        val tenantParty = parties.tenant(actor.tenantId)
        val repParty = parties.salesRep(actor.tenantId, request.salesRepUserId)
        val accountParty = parties.account(actor.tenantId, request.accountId)
        val kinds = when (request.fulfillmentSourceType) {
            "tenant_central" -> listOf("internal_supply", "account_sale")
            "external_supplier" -> listOf("external_purchase", "account_sale")
            else -> throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val supplierParty = if (request.fulfillmentSourceType == "external_supplier")
            parties.supplier(actor.tenantId, request.supplierId ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)) else null
        return kinds.map { kind ->
            val seller = when {
                kind == "external_purchase" -> requireNotNull(supplierParty)
                kind == "account_sale" ->
                    parties.accountSaleSeller(actor.tenantId, request.salesRepUserId)
                else -> tenantParty
            }
            val buyer = if (kind == "account_sale") accountParty else repParty
            val previewLines = lines.mapIndexed { index, line ->
                val variant = pricing.variants.getValue(line.productVariantId)
                val product = productMap[variant.productId] ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
                val price = when (kind) {
                    "account_sale" -> line.saleUnitPriceSnapshot
                    "internal_supply" -> pricing.dispatch.getValue(product.id).dispatchUnitPrice
                    else -> {
                        val priceRow = line.supplierProductMappingId?.let(pricing.purchase::get)
                            ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                        pricing.adjustedPurchase[line.id] ?: priceRow.purchaseBaseUnitPrice
                    }
                }
                PurchaseStatementLineDto(id = previewId("$requestId:$kind:${line.id}"), lineNo = index + 1, lineType = "chargeable",
                    productCodeSnapshot = (product.code ?: variant.sku).orEmpty(), productNameSnapshot = product.name,
                    variantNameSnapshot = variant.displayName, enteredQuantitySnapshot = line.requestedQuantity,
                    packUnitNameSnapshot = product.baseUnitCode, packUnitCodeSnapshot = product.baseUnitCode,
                    baseUnitsPerPackSnapshot = 1, quantityBase = line.requestedQuantity, baseUnitCodeSnapshot = product.baseUnitCode,
                    baseUnitPriceSnapshot = price, packUnitPriceSnapshot = price,
                    lineAmount = price.multiply(line.requestedQuantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP),
                    packInputDescriptionSnapshot = "${line.requestedQuantity}${product.baseUnitCode}", promotionMemoSnapshot = null)
            }
            val amount = previewLines.fold(BigDecimal.ZERO) { total, line -> total.add(line.lineAmount) }
            PurchaseStatementDto(id = previewId("$requestId:$kind"), statementNo = "미리보기", statementTypeCode = kind,
                versionNo = 0, statementStatus = "draft", purchaseRequestHeaderId = null, requestRevisionNoSnapshot = 0,
                purchaseTransactionId = null, supplierId = seller.supplierId, supplierNameSnapshot = seller.legalName,
                supplierRegistrationNoSnapshot = seller.registrationNo, supplierBusinessTypeSnapshot = seller.businessType,
                supplierBusinessItemSnapshot = seller.businessItem, supplierRepresentativeNameSnapshot = seller.representativeName,
                supplierAddressSnapshot = seller.address, buyerLegalNameSnapshot = buyer.legalName,
                buyerRegistrationNoSnapshot = buyer.registrationNo, buyerBusinessTypeSnapshot = buyer.businessType,
                buyerBusinessItemSnapshot = buyer.businessItem, buyerRepresentativeNameSnapshot = buyer.representativeName,
                buyerAddressSnapshot = buyer.address, responsibleUserNameSnapshot = responsible.displayName,
                deliveryLocationNameSnapshot = if (kind == "account_sale") listOfNotNull(request.addressLine1Snapshot, request.addressLine2Snapshot).joinToString(" ") else null,
                receiverNameSnapshot = if (kind == "account_sale") request.recipientNameSnapshot else responsible.displayName,
                statementDate = date, supplyAmount = InclusiveWonTax.split(amount).supply,
                vatAmount = InclusiveWonTax.split(amount).vat, totalAmount = amount,
                goodsSettlementAmount = amount.takeIf { kind != "account_sale" },
                previousPayableBalanceSnapshot = if (kind == "account_sale") account.currentReceivableBalance else null,
                currentPayableBalanceSnapshot = if (kind == "account_sale") account.currentReceivableBalance.add(amount) else null,
                issuedAt = now, sourceSalesTransactionId = null, sourceCourierShipmentId = null,
                sellerPartyType = seller.partyType, sellerTenantId = seller.tenantId, sellerSalesRepUserId = seller.salesRepUserId,
                buyerPartyType = buyer.partyType, buyerTenantId = buyer.tenantId, buyerAccountId = buyer.accountId,
                buyerSalesRepUserId = buyer.salesRepUserId, lines = previewLines)
        }
    }

    private fun previewId(value: String) = UUID.nameUUIDFromBytes("courier-preview:$value".toByteArray(Charsets.UTF_8))
}
