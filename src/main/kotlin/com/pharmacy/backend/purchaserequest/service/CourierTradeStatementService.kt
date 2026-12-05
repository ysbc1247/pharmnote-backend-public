package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.courier.repository.CourierRequestHeaderRepository
import com.pharmacy.backend.courier.repository.CourierShipmentHeaderRepository
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import com.pharmacy.backend.purchase.repository.PurchaseTransactionDetailRepository
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementLineEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.mapper.PurchaseRequestEntityMapper
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementLineRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementRepository
import com.pharmacy.backend.sales.entity.SalesTransactionHeaderEntity
import com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import com.pharmacy.backend.supply.repository.InternalSupplyDetailRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CourierTradeStatementService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val statementRepository: PurchaseStatementRepository,
    private val statementLineRepository: PurchaseStatementLineRepository,
    private val purchaseDetailRepository: PurchaseTransactionDetailRepository,
    private val salesDetailRepository: SalesTransactionDetailRepository,
    private val salesHeaderRepository: SalesTransactionHeaderRepository,
    private val internalSupplyDetailRepository: InternalSupplyDetailRepository,
    private val supplierRepository: SupplierRepository,
    private val accountRepository: AccountRepository,
    private val appUserRepository: AppUserRepository,
    private val variantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val requestRepository: CourierRequestHeaderRepository,
    private val shipmentRepository: CourierShipmentHeaderRepository,
    private val mapper: PurchaseRequestEntityMapper,
    private val partyService: TradeStatementPartyService,
) {
    @Transactional
    fun createExternalCourierStatements(
        purchase: PurchaseTransactionHeaderEntity,
        sale: SalesTransactionHeaderEntity,
        request: com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity,
        payableLedger: SupplierPayableLedgerEntity,
        issuedByUserId: UUID,
        issuedAt: Instant,
    ): List<PurchaseStatementEntity> {
        val shipmentId = requireNotNull(purchase.courierShipmentId)
        statementRepository.findAllByTenantIdAndSourceCourierShipmentIdOrderByStatementTypeCodeAsc(
            purchase.tenantId,
            shipmentId,
        ).takeIf { it.size == 2 }?.let { return it }
        val supplier = supplierRepository.findByTenantIdAndId(purchase.tenantId, purchase.supplierId)
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        val account = accountRepository.findByTenantIdAndId(sale.tenantId, sale.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        val responsible = appUserRepository.findByTenantIdAndId(sale.tenantId, sale.salesRepUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val supplierParty = partyService.supplier(purchase.tenantId, purchase.supplierId)
        val salesRepParty = partyService.salesRep(sale.tenantId, sale.salesRepUserId)
        val accountParty = partyService.account(sale.tenantId, sale.accountId)
        val accountSaleSeller = partyService.accountSaleSeller(sale.tenantId, sale.salesRepUserId)
        val purchaseDetails = purchaseDetailRepository
            .findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(purchase.tenantId, purchase.id)
        val salesDetails = salesDetailRepository
            .findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(sale.tenantId, sale.id)
        val variantIds = (purchaseDetails.map { it.productVariantId } +
            salesDetails.map { it.productVariantId }).toSet()
        val variants = variantRepository.findAllByTenantIdAndIdIn(purchase.tenantId, variantIds)
            .associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            purchase.tenantId,
            variants.values.map { it.productId }.toSet(),
        ).associateBy { it.id }
        if (variants.keys != variantIds || products.size != variants.values.map { it.productId }.toSet().size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }

        val externalId = deterministicId("trade-statement:$shipmentId:external_purchase")
        val external = PurchaseStatementEntity(
            id = externalId,
            tenantId = purchase.tenantId,
            statementNo = statementNo(shipmentId, "P"),
            versionNo = 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = 0,
            purchaseTransactionId = purchase.id,
            supplierId = supplierParty.supplierId,
            supplierNameSnapshot = supplierParty.legalName,
            supplierRegistrationNoSnapshot = supplierParty.registrationNo,
            supplierBusinessTypeSnapshot = supplierParty.businessType,
            supplierBusinessItemSnapshot = supplierParty.businessItem,
            supplierRepresentativeNameSnapshot = supplierParty.representativeName,
            supplierAddressSnapshot = supplierParty.address,
            buyerTenantId = salesRepParty.tenantId,
            buyerLegalNameSnapshot = salesRepParty.legalName,
            buyerRegistrationNoSnapshot = salesRepParty.registrationNo,
            buyerBusinessTypeSnapshot = salesRepParty.businessType,
            buyerBusinessItemSnapshot = salesRepParty.businessItem,
            buyerRepresentativeNameSnapshot = salesRepParty.representativeName,
            buyerAddressSnapshot = salesRepParty.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = null,
            deliveryLocationNameSnapshot = null,
            receiverNameSnapshot = responsible.displayName,
            statementDate = purchase.transactionDate,
            supplyAmount = InclusiveWonTax.split(payableLedger.amountDelta).supply,
            vatAmount = InclusiveWonTax.split(payableLedger.amountDelta).vat,
            totalAmount = payableLedger.amountDelta,
            goodsSettlementAmount = purchase.totalAmount,
            shippingFee = request.shippingFee,
            shippingFeeSupplyAmount = InclusiveWonTax.split(payableLedger.amountDelta).supply.subtract(purchase.purchaseSupplyAmount),
            shippingFeeVatAmount = InclusiveWonTax.split(payableLedger.amountDelta).vat.subtract(purchase.purchaseVatAmount),
            previousPayableBalanceSnapshot = payableLedger.balanceAfter.subtract(payableLedger.amountDelta),
            currentPayableBalanceSnapshot = payableLedger.balanceAfter,
            issuedByUserId = issuedByUserId,
            issuedAt = issuedAt,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            statementTypeCode = EXTERNAL_PURCHASE,
            sourceCourierShipmentId = shipmentId,
            sellerPartyType = supplierParty.partyType,
            sellerTenantId = supplierParty.tenantId,
            sellerSalesRepUserId = supplierParty.salesRepUserId,
            buyerPartyType = salesRepParty.partyType,
            buyerAccountId = salesRepParty.accountId,
            buyerSalesRepUserId = salesRepParty.salesRepUserId,
            fulfillmentSupplierId = supplier.id,
            payloadHash = hash("$shipmentId|$EXTERNAL_PURCHASE|${payableLedger.amountDelta}|${request.shippingFee}"),
        )
        val externalTaxes = InclusiveWonTax.allocate(purchaseDetails.map { it.purchaseAmount }, purchase.purchaseSupplyAmount)
        val externalLines = purchaseDetails.mapIndexed { index, detail ->
            val variant = variants.getValue(detail.productVariantId)
            val product = products.getValue(variant.productId)
            PurchaseStatementLineEntity(
                id = deterministicId("trade-statement-line:$externalId:${detail.id}"),
                tenantId = purchase.tenantId,
                purchaseStatementId = externalId,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = detail.purchaseRequestDetailId,
                purchaseTransactionDetailId = detail.id,
                productCodeSnapshot = (product.code ?: variant.sku),
                productNameSnapshot = product.name,
                variantNameSnapshot = variant.displayName,
                enteredQuantitySnapshot = detail.purchasedBaseQuantity,
                packUnitNameSnapshot = detail.chargeableUnitCodeSnapshot,
                packUnitCodeSnapshot = detail.chargeableUnitCodeSnapshot,
                baseUnitsPerPackSnapshot = 1,
                quantityBase = detail.purchasedBaseQuantity,
                baseUnitCodeSnapshot = detail.chargeableUnitCodeSnapshot,
                baseUnitPriceSnapshot = detail.purchaseBaseUnitPriceSnapshot,
                packUnitPriceSnapshot = detail.purchaseBaseUnitPriceSnapshot,
                lineAmount = detail.purchaseAmount,
                lineSupplyAmount = externalTaxes[index].supply,
                lineVatAmount = externalTaxes[index].vat,
                packInputDescriptionSnapshot = "${detail.purchasedBaseQuantity}${detail.chargeableUnitCodeSnapshot}",
                promotionMemoSnapshot = detail.promotionMemo,
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = product.productNameAbbr,
                specificationSnapshot = variant.specificationText,
                priceBasisCode = "purchase_base_unit_price",
            )
        }

        val saleId = deterministicId("trade-statement:$shipmentId:account_sale")
        val accountAddress = joinAddress(account.postalCode, account.addressLine1, account.addressLine2)
        val deliveryAddress = joinAddress(request.addressLine1Snapshot, request.addressLine2Snapshot)
        val accountSale = PurchaseStatementEntity(
            id = saleId,
            tenantId = sale.tenantId,
            statementNo = statementNo(shipmentId, "S"),
            versionNo = 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = 0,
            purchaseTransactionId = null,
            supplierId = null,
            supplierNameSnapshot = accountSaleSeller.legalName,
            supplierRegistrationNoSnapshot = accountSaleSeller.registrationNo,
            supplierBusinessTypeSnapshot = accountSaleSeller.businessType,
            supplierBusinessItemSnapshot = accountSaleSeller.businessItem,
            supplierRepresentativeNameSnapshot = accountSaleSeller.representativeName,
            supplierAddressSnapshot = accountSaleSeller.address,
            buyerTenantId = null,
            buyerLegalNameSnapshot = accountParty.legalName,
            buyerRegistrationNoSnapshot = accountParty.registrationNo,
            buyerBusinessTypeSnapshot = accountParty.businessType,
            buyerBusinessItemSnapshot = accountParty.businessItem,
            buyerRepresentativeNameSnapshot = accountParty.representativeName,
            buyerAddressSnapshot = accountParty.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = null,
            deliveryLocationNameSnapshot = null,
            receiverNameSnapshot = request.recipientNameSnapshot,
            statementDate = sale.transactionAt.atZone(ZoneOffset.UTC).toLocalDate(),
            supplyAmount = InclusiveWonTax.split(sale.totalAmount).supply,
            vatAmount = InclusiveWonTax.split(sale.totalAmount).vat,
            totalAmount = sale.totalAmount,
            previousPayableBalanceSnapshot = null,
            currentPayableBalanceSnapshot = null,
            issuedByUserId = issuedByUserId,
            issuedAt = issuedAt,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            statementTypeCode = ACCOUNT_SALE,
            sourceSalesTransactionId = sale.id,
            sourceCourierShipmentId = shipmentId,
            sellerPartyType = accountSaleSeller.partyType,
            sellerTenantId = accountSaleSeller.tenantId,
            sellerSalesRepUserId = accountSaleSeller.salesRepUserId,
            buyerPartyType = accountParty.partyType,
            buyerAccountId = accountParty.accountId,
            buyerSalesRepUserId = accountParty.salesRepUserId,
            fulfillmentSupplierId = supplier.id,
            deliveryAddressSnapshot = deliveryAddress,
            payloadHash = hash("$shipmentId|$ACCOUNT_SALE|${sale.totalAmount}"),
        )
        val saleTaxes = InclusiveWonTax.allocate(salesDetails.map { it.amount }, accountSale.supplyAmount)
        val saleLines = salesDetails.mapIndexed { index, detail ->
            val variant = variants.getValue(detail.productVariantId)
            val product = products.getValue(variant.productId)
            PurchaseStatementLineEntity(
                id = deterministicId("trade-statement-line:$saleId:${detail.id}"),
                tenantId = sale.tenantId,
                purchaseStatementId = saleId,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = null,
                purchaseTransactionDetailId = null,
                productCodeSnapshot = (product.code ?: variant.sku),
                productNameSnapshot = product.name,
                variantNameSnapshot = variant.displayName,
                enteredQuantitySnapshot = detail.quantity,
                packUnitNameSnapshot = product.baseUnitCode,
                packUnitCodeSnapshot = product.baseUnitCode,
                baseUnitsPerPackSnapshot = 1,
                quantityBase = detail.quantity,
                baseUnitCodeSnapshot = product.baseUnitCode,
                baseUnitPriceSnapshot = detail.unitPriceSnapshot,
                packUnitPriceSnapshot = detail.unitPriceSnapshot,
                lineAmount = detail.amount,
                packInputDescriptionSnapshot = "${detail.quantity}${product.baseUnitCode}",
                promotionMemoSnapshot = detail.memo,
                sourceSalesTransactionDetailId = detail.id,
                lineSupplyAmount = saleTaxes[index].supply,
                lineVatAmount = saleTaxes[index].vat,
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = product.productNameAbbr,
                specificationSnapshot = variant.specificationText,
                priceBasisCode = "actual_account_sale_price",
            )
        }
        jpaInsertRepository.insert(external)
        jpaInsertRepository.insertAll(externalLines)
        jpaInsertRepository.insert(accountSale)
        jpaInsertRepository.insertAll(saleLines)
        return listOf(external, accountSale)
    }

    @Transactional
    fun createCentralCourierStatements(
        internalSupply: InternalSupplyHeaderEntity,
        settlementLedger: SupplierPayableLedgerEntity,
        sale: SalesTransactionHeaderEntity,
        request: com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity,
        issuedByUserId: UUID,
        issuedAt: Instant,
    ): List<PurchaseStatementEntity> {
        val shipmentId = requireNotNull(internalSupply.sourceCourierShipmentId)
        statementRepository.findAllByTenantIdAndSourceCourierShipmentIdOrderByStatementTypeCodeAsc(
            internalSupply.tenantId,
            shipmentId,
        ).takeIf { it.size == 2 }?.let { return it }
        val account = accountRepository.findByTenantIdAndId(sale.tenantId, sale.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        val responsible = appUserRepository.findByTenantIdAndId(sale.tenantId, sale.salesRepUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val tenantParty = partyService.tenant(internalSupply.tenantId)
        val salesRepParty = partyService.salesRep(sale.tenantId, sale.salesRepUserId)
        val accountParty = partyService.account(sale.tenantId, sale.accountId)
        val accountSaleSeller = partyService.accountSaleSeller(sale.tenantId, request.salesRepUserId)
        val supplyDetails = internalSupplyDetailRepository
            .findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
                internalSupply.tenantId,
                internalSupply.id,
            )
        val salesDetails = salesDetailRepository
            .findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(sale.tenantId, sale.id)
        val variantIds = (supplyDetails.map { it.productVariantId } +
            salesDetails.map { it.productVariantId }).toSet()
        val variants = variantRepository.findAllByTenantIdAndIdIn(
            internalSupply.tenantId,
            variantIds,
        ).associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            internalSupply.tenantId,
            variants.values.map { it.productId }.toSet(),
        ).associateBy { it.id }
        if (variants.keys != variantIds || products.size != variants.values.map { it.productId }.toSet().size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }

        val internalId = deterministicId("trade-statement:$shipmentId:internal_supply")
        val internal = PurchaseStatementEntity(
            id = internalId,
            tenantId = internalSupply.tenantId,
            statementNo = statementNo(shipmentId, "I"),
            versionNo = 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = 0,
            purchaseTransactionId = null,
            supplierId = null,
            supplierNameSnapshot = tenantParty.legalName,
            supplierRegistrationNoSnapshot = tenantParty.registrationNo,
            supplierBusinessTypeSnapshot = tenantParty.businessType,
            supplierBusinessItemSnapshot = tenantParty.businessItem,
            supplierRepresentativeNameSnapshot = tenantParty.representativeName,
            supplierAddressSnapshot = tenantParty.address,
            buyerTenantId = null,
            buyerLegalNameSnapshot = salesRepParty.legalName,
            buyerRegistrationNoSnapshot = salesRepParty.registrationNo,
            buyerBusinessTypeSnapshot = salesRepParty.businessType,
            buyerBusinessItemSnapshot = salesRepParty.businessItem,
            buyerRepresentativeNameSnapshot = salesRepParty.representativeName,
            buyerAddressSnapshot = salesRepParty.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = internalSupply.fromStockLocationId,
            deliveryLocationNameSnapshot = null,
            receiverNameSnapshot = responsible.displayName,
            statementDate = internalSupply.supplyDate,
            supplyAmount = InclusiveWonTax.split(settlementLedger.amountDelta).supply,
            vatAmount = InclusiveWonTax.split(settlementLedger.amountDelta).vat,
            totalAmount = settlementLedger.amountDelta,
            goodsSettlementAmount = internalSupply.totalValue,
            shippingFee = request.shippingFee,
            shippingFeeSupplyAmount = InclusiveWonTax.split(settlementLedger.amountDelta).supply.subtract(InclusiveWonTax.split(internalSupply.totalValue).supply),
            shippingFeeVatAmount = InclusiveWonTax.split(settlementLedger.amountDelta).vat.subtract(InclusiveWonTax.split(internalSupply.totalValue).vat),
            previousPayableBalanceSnapshot = settlementLedger.balanceAfter.subtract(settlementLedger.amountDelta),
            currentPayableBalanceSnapshot = settlementLedger.balanceAfter,
            issuedByUserId = issuedByUserId,
            issuedAt = issuedAt,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            statementTypeCode = INTERNAL_SUPPLY,
            sourceInternalSupplyId = internalSupply.id,
            sourceCourierShipmentId = shipmentId,
            sellerPartyType = tenantParty.partyType,
            sellerTenantId = tenantParty.tenantId,
            sellerSalesRepUserId = tenantParty.salesRepUserId,
            buyerPartyType = salesRepParty.partyType,
            buyerAccountId = salesRepParty.accountId,
            buyerSalesRepUserId = salesRepParty.salesRepUserId,
            payloadHash = hash("$shipmentId|$INTERNAL_SUPPLY|${settlementLedger.amountDelta}|${request.shippingFee}"),
        )
        val internalTaxes = InclusiveWonTax.allocate(supplyDetails.map { it.amount }, InclusiveWonTax.split(internalSupply.totalValue).supply)
        val internalLines = supplyDetails.mapIndexed { index, detail ->
            val variant = variants.getValue(detail.productVariantId)
            val product = products.getValue(variant.productId)
            PurchaseStatementLineEntity(
                id = deterministicId("trade-statement-line:$internalId:${detail.id}"),
                tenantId = internalSupply.tenantId,
                purchaseStatementId = internalId,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = null,
                purchaseTransactionDetailId = null,
                productCodeSnapshot = (product.code ?: variant.sku),
                productNameSnapshot = product.name,
                variantNameSnapshot = variant.displayName,
                enteredQuantitySnapshot = detail.quantity,
                packUnitNameSnapshot = product.baseUnitCode,
                packUnitCodeSnapshot = product.baseUnitCode,
                baseUnitsPerPackSnapshot = 1,
                quantityBase = detail.quantity,
                baseUnitCodeSnapshot = product.baseUnitCode,
                baseUnitPriceSnapshot = detail.dispatchUnitPriceSnapshot,
                packUnitPriceSnapshot = detail.dispatchUnitPriceSnapshot,
                lineAmount = detail.amount,
                packInputDescriptionSnapshot = "${detail.quantity}${product.baseUnitCode}",
                promotionMemoSnapshot = null,
                sourceInternalSupplyDetailId = detail.id,
                lineSupplyAmount = internalTaxes[index].supply,
                lineVatAmount = internalTaxes[index].vat,
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = product.productNameAbbr,
                specificationSnapshot = variant.specificationText,
                priceBasisCode = "dispatch_unit_price",
            )
        }

        val saleId = deterministicId("trade-statement:$shipmentId:account_sale")
        val accountAddress = joinAddress(account.postalCode, account.addressLine1, account.addressLine2)
        val deliveryAddress = joinAddress(request.addressLine1Snapshot, request.addressLine2Snapshot)
        val accountSale = PurchaseStatementEntity(
            id = saleId,
            tenantId = sale.tenantId,
            statementNo = statementNo(shipmentId, "S"),
            versionNo = 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = 0,
            purchaseTransactionId = null,
            supplierId = null,
            supplierNameSnapshot = accountSaleSeller.legalName,
            supplierRegistrationNoSnapshot = accountSaleSeller.registrationNo,
            supplierBusinessTypeSnapshot = accountSaleSeller.businessType,
            supplierBusinessItemSnapshot = accountSaleSeller.businessItem,
            supplierRepresentativeNameSnapshot = accountSaleSeller.representativeName,
            supplierAddressSnapshot = accountSaleSeller.address,
            buyerTenantId = null,
            buyerLegalNameSnapshot = accountParty.legalName,
            buyerRegistrationNoSnapshot = accountParty.registrationNo,
            buyerBusinessTypeSnapshot = accountParty.businessType,
            buyerBusinessItemSnapshot = accountParty.businessItem,
            buyerRepresentativeNameSnapshot = accountParty.representativeName,
            buyerAddressSnapshot = accountParty.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = internalSupply.fromStockLocationId,
            deliveryLocationNameSnapshot = null,
            receiverNameSnapshot = request.recipientNameSnapshot,
            statementDate = sale.transactionAt.atZone(ZoneOffset.UTC).toLocalDate(),
            supplyAmount = InclusiveWonTax.split(sale.totalAmount).supply,
            vatAmount = InclusiveWonTax.split(sale.totalAmount).vat,
            totalAmount = sale.totalAmount,
            previousPayableBalanceSnapshot = null,
            currentPayableBalanceSnapshot = null,
            issuedByUserId = issuedByUserId,
            issuedAt = issuedAt,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            statementTypeCode = ACCOUNT_SALE,
            sourceSalesTransactionId = sale.id,
            sourceCourierShipmentId = shipmentId,
            sellerPartyType = accountSaleSeller.partyType,
            sellerTenantId = accountSaleSeller.tenantId,
            sellerSalesRepUserId = accountSaleSeller.salesRepUserId,
            buyerPartyType = accountParty.partyType,
            buyerAccountId = accountParty.accountId,
            buyerSalesRepUserId = accountParty.salesRepUserId,
            deliveryAddressSnapshot = deliveryAddress,
            payloadHash = hash("$shipmentId|$ACCOUNT_SALE|${sale.totalAmount}"),
        )
        val saleTaxes = InclusiveWonTax.allocate(salesDetails.map { it.amount }, accountSale.supplyAmount)
        val saleLines = salesDetails.mapIndexed { index, detail ->
            val variant = variants.getValue(detail.productVariantId)
            val product = products.getValue(variant.productId)
            PurchaseStatementLineEntity(
                id = deterministicId("trade-statement-line:$saleId:${detail.id}"),
                tenantId = sale.tenantId,
                purchaseStatementId = saleId,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = null,
                purchaseTransactionDetailId = null,
                productCodeSnapshot = (product.code ?: variant.sku),
                productNameSnapshot = product.name,
                variantNameSnapshot = variant.displayName,
                enteredQuantitySnapshot = detail.quantity,
                packUnitNameSnapshot = product.baseUnitCode,
                packUnitCodeSnapshot = product.baseUnitCode,
                baseUnitsPerPackSnapshot = 1,
                quantityBase = detail.quantity,
                baseUnitCodeSnapshot = product.baseUnitCode,
                baseUnitPriceSnapshot = detail.unitPriceSnapshot,
                packUnitPriceSnapshot = detail.unitPriceSnapshot,
                lineAmount = detail.amount,
                packInputDescriptionSnapshot = "${detail.quantity}${product.baseUnitCode}",
                promotionMemoSnapshot = detail.memo,
                sourceSalesTransactionDetailId = detail.id,
                lineSupplyAmount = saleTaxes[index].supply,
                lineVatAmount = saleTaxes[index].vat,
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = product.productNameAbbr,
                specificationSnapshot = variant.specificationText,
                priceBasisCode = "actual_account_sale_price",
            )
        }
        internalSupply.finalTradeStatementId = internal.id
        jpaInsertRepository.insert(internal)
        jpaInsertRepository.insertAll(internalLines)
        jpaInsertRepository.insert(accountSale)
        jpaInsertRepository.insertAll(saleLines)
        return listOf(internal, accountSale)
    }

    @Transactional
    fun createVehicleCourierStatement(
        sale: SalesTransactionHeaderEntity,
        issuedByUserId: UUID,
        issuedAt: Instant,
    ): PurchaseStatementEntity {
        statementRepository
            .findFirstByTenantIdAndSourceSalesTransactionIdAndStatementTypeCodeOrderByVersionNoDesc(
                sale.tenantId,
                sale.id,
                ACCOUNT_SALE,
            )?.let { return it }
        val account = accountRepository.findByTenantIdAndId(sale.tenantId, sale.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        val responsible = appUserRepository.findByTenantIdAndId(sale.tenantId, sale.salesRepUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val accountParty = partyService.account(sale.tenantId, sale.accountId)
        val accountSaleSeller = partyService.accountSaleSeller(sale.tenantId, sale.salesRepUserId)
        val salesDetails = salesDetailRepository
            .findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(sale.tenantId, sale.id)
        val variantIds = salesDetails.map { it.productVariantId }.toSet()
        val variants = variantRepository.findAllByTenantIdAndIdIn(sale.tenantId, variantIds)
            .associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            sale.tenantId,
            variants.values.map { it.productId }.toSet(),
        ).associateBy { it.id }
        if (variants.keys != variantIds || products.size != variants.values.map { it.productId }.toSet().size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val delivery = com.pharmacy.backend.account.service.EffectiveAccountDelivery.resolve(account).requireComplete()
        val deliveryAddress = joinAddress(delivery.postalCode, delivery.addressLine1, delivery.addressLine2)
        val statementId = deterministicId("trade-statement:${sale.id}:account_sale")
        val statement = PurchaseStatementEntity(
            id = statementId,
            tenantId = sale.tenantId,
            statementNo = statementNo(sale.id, "S"),
            versionNo = 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = 0,
            purchaseTransactionId = null,
            supplierId = null,
            supplierNameSnapshot = accountSaleSeller.legalName,
            supplierRegistrationNoSnapshot = accountSaleSeller.registrationNo,
            supplierBusinessTypeSnapshot = accountSaleSeller.businessType,
            supplierBusinessItemSnapshot = accountSaleSeller.businessItem,
            supplierRepresentativeNameSnapshot = accountSaleSeller.representativeName,
            supplierAddressSnapshot = accountSaleSeller.address,
            buyerTenantId = null,
            buyerLegalNameSnapshot = accountParty.legalName,
            buyerRegistrationNoSnapshot = accountParty.registrationNo,
            buyerBusinessTypeSnapshot = accountParty.businessType,
            buyerBusinessItemSnapshot = accountParty.businessItem,
            buyerRepresentativeNameSnapshot = accountParty.representativeName,
            buyerAddressSnapshot = accountParty.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = sale.inventorySourceStockLocationId,
            deliveryLocationNameSnapshot = null,
            receiverNameSnapshot = delivery.recipientName,
            statementDate = sale.transactionAt.atZone(ZoneOffset.UTC).toLocalDate(),
            supplyAmount = InclusiveWonTax.split(sale.totalAmount).supply,
            vatAmount = InclusiveWonTax.split(sale.totalAmount).vat,
            totalAmount = sale.totalAmount,
            previousPayableBalanceSnapshot = null,
            currentPayableBalanceSnapshot = null,
            issuedByUserId = issuedByUserId,
            issuedAt = issuedAt,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            statementTypeCode = ACCOUNT_SALE,
            sourceSalesTransactionId = sale.id,
            sellerPartyType = accountSaleSeller.partyType,
            sellerTenantId = accountSaleSeller.tenantId,
            sellerSalesRepUserId = accountSaleSeller.salesRepUserId,
            buyerPartyType = accountParty.partyType,
            buyerAccountId = accountParty.accountId,
            buyerSalesRepUserId = accountParty.salesRepUserId,
            fulfillmentSupplierId = null,
            deliveryAddressSnapshot = deliveryAddress,
            payloadHash = hash("${sale.id}|$ACCOUNT_SALE|${sale.totalAmount}"),
        )
        val saleTaxes = InclusiveWonTax.allocate(salesDetails.map { it.amount }, statement.supplyAmount)
        val lines = salesDetails.mapIndexed { index, detail ->
            val variant = variants.getValue(detail.productVariantId)
            val product = products.getValue(variant.productId)
            PurchaseStatementLineEntity(
                id = deterministicId("trade-statement-line:$statementId:${detail.id}"),
                tenantId = sale.tenantId,
                purchaseStatementId = statementId,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = null,
                purchaseTransactionDetailId = null,
                productCodeSnapshot = (product.code ?: variant.sku),
                productNameSnapshot = product.name,
                variantNameSnapshot = variant.displayName,
                enteredQuantitySnapshot = detail.quantity,
                packUnitNameSnapshot = product.baseUnitCode,
                packUnitCodeSnapshot = product.baseUnitCode,
                baseUnitsPerPackSnapshot = 1,
                quantityBase = detail.quantity,
                baseUnitCodeSnapshot = product.baseUnitCode,
                baseUnitPriceSnapshot = detail.unitPriceSnapshot,
                packUnitPriceSnapshot = detail.unitPriceSnapshot,
                lineAmount = detail.amount,
                packInputDescriptionSnapshot = "${detail.quantity}${product.baseUnitCode}",
                promotionMemoSnapshot = detail.memo,
                sourceSalesTransactionDetailId = detail.id,
                lineSupplyAmount = saleTaxes[index].supply,
                lineVatAmount = saleTaxes[index].vat,
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = product.productNameAbbr,
                specificationSnapshot = variant.specificationText,
                priceBasisCode = "actual_account_sale_price",
            )
        }
        jpaInsertRepository.insert(statement)
        jpaInsertRepository.insertAll(lines)
        return statement
    }

    @Transactional(readOnly = true)
    fun authorizedRequest(actor: ActorDto, requestId: UUID): com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity {
        val request = requestRepository.findByTenantIdAndId(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorize(actor, request.supplierId, request.salesRepUserId)
        return request
    }

    @Transactional(readOnly = true)
    fun list(actor: ActorDto, requestId: UUID): List<PurchaseStatementDto> {
        authorizedRequest(actor, requestId)
        val shipment = shipmentRepository.findByTenantIdAndCourierRequestId(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        return statementRepository
            .findAllByTenantIdAndSourceCourierShipmentIdOrderByStatementTypeCodeAsc(
                actor.tenantId,
                shipment.id,
            ).map { statement ->
                mapper.toDto(statement).copy(
                    lines = statementLineRepository
                        .findAllByTenantIdAndPurchaseStatementIdOrderByLineNoAsc(
                            actor.tenantId,
                            statement.id,
                        ).map(mapper::toDto),
                )
            }
    }

    @Transactional(readOnly = true)
    fun getSalesStatement(actor: ActorDto, transactionId: UUID): PurchaseStatementDto {
        val sale = salesHeaderRepository.findByTenantIdAndId(actor.tenantId, transactionId)
            ?: throw BusinessException(ErrorCode.SALES_TRANSACTION_NOT_FOUND)
        if (actor.role !in setOf(AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        if (AuthorizationService.ADMIN_ROLE !in actor.roles && sale.salesRepUserId != actor.userId) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        val statement = statementRepository
            .findFirstByTenantIdAndSourceSalesTransactionIdAndStatementTypeCodeOrderByVersionNoDesc(
                actor.tenantId,
                transactionId,
                ACCOUNT_SALE,
            ) ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        return mapper.toDto(statement).copy(
            lines = statementLineRepository
                .findAllByTenantIdAndPurchaseStatementIdOrderByLineNoAsc(
                    actor.tenantId,
                    statement.id,
                ).map(mapper::toDto),
        )
    }

    private fun authorize(actor: ActorDto, supplierId: UUID?, responsibleUserId: UUID) {
        if (AuthorizationService.ADMIN_ROLE in actor.roles) return
        when (actor.role) {
            AuthorizationService.SALES_REP_ROLE -> if (actor.userId != responsibleUserId) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
            AuthorizationService.SUPPLIER_ROLE -> {
                val scoped = supplierRepository.findByTenantIdAndSupplierUserId(actor.tenantId, actor.userId)
                if (scoped?.id != supplierId) throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
            else -> throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
    }

    private fun statementNo(shipmentId: UUID, suffix: String): String =
        "TS-${shipmentId.toString().replace("-", "").take(10).uppercase()}-$suffix"

    private fun deterministicId(value: String): UUID = UUID.nameUUIDFromBytes(
        value.toByteArray(StandardCharsets.UTF_8),
    )

    private fun hash(value: String): String = "sha256:" + MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun joinAddress(vararg values: String?): String? = values
        .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
        .joinToString(" ")
        .takeIf(String::isNotBlank)

    private companion object {
        val ZERO: BigDecimal = BigDecimal.ZERO.setScale(0)
        const val FINAL = "final"
        const val EXTERNAL_PURCHASE = "external_purchase"
        const val INTERNAL_SUPPLY = "internal_supply"
        const val ACCOUNT_SALE = "account_sale"
        const val SUPPLIER = "supplier"
        const val TENANT = "tenant"
        const val ACCOUNT = "account"
        const val SALES_REP = "sales_rep"
        const val CHARGEABLE = "chargeable"
    }
}
