package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.repository.TenantRepository
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TradeStatementPartyService(
    private val tenantRepository: TenantRepository,
    private val supplierRepository: SupplierRepository,
    private val accountRepository: AccountRepository,
    private val appUserRepository: AppUserRepository,
) {
    @Transactional(readOnly = true)
    fun tenant(tenantId: UUID): TradeStatementPartySnapshot {
        val tenant = tenantRepository.findById(tenantId).orElseThrow {
            BusinessException(ErrorCode.TENANT_NOT_FOUND)
        }
        return TradeStatementPartySnapshot(
            partyType = TENANT,
            tenantId = tenant.id,
            legalName = tenant.legalName ?: tenant.name,
            registrationNo = tenant.businessRegistrationNumber,
            businessType = tenant.businessType,
            businessItem = tenant.businessItem,
            representativeName = tenant.representativeName,
            address = joinAddress(tenant.postalCode, tenant.addressLine1, tenant.addressLine2),
        )
    }

    @Transactional(readOnly = true)
    fun supplier(tenantId: UUID, supplierId: UUID): TradeStatementPartySnapshot {
        val supplier = supplierRepository.findByTenantIdAndId(tenantId, supplierId)
            ?: throw BusinessException(ErrorCode.TRADE_STATEMENT_PARTY_INVALID)
        return TradeStatementPartySnapshot(
            partyType = SUPPLIER,
            supplierId = supplier.id,
            legalName = supplier.name,
            registrationNo = supplier.businessRegistrationNumber,
            businessType = supplier.businessType,
            businessItem = supplier.businessItem,
            representativeName = supplier.representativeName,
            address = joinAddress(supplier.postalCode, supplier.addressLine1 ?: supplier.address, supplier.addressLine2),
        )
    }

    @Transactional(readOnly = true)
    fun salesRep(tenantId: UUID, userId: UUID): TradeStatementPartySnapshot {
        val user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            ?: throw BusinessException(ErrorCode.TRADE_STATEMENT_PARTY_INVALID)
        return TradeStatementPartySnapshot(
            partyType = SALES_REP,
            salesRepUserId = user.id,
            legalName = user.businessName ?: user.displayName,
            registrationNo = user.registrationNo,
            businessType = user.businessType,
            businessItem = user.businessItem,
            representativeName = user.representativeName,
            address = joinAddress(user.postalCode, user.address1, user.address2),
        )
    }

    @Transactional(readOnly = true)
    fun account(tenantId: UUID, accountId: UUID): TradeStatementPartySnapshot {
        val account = accountRepository.findByTenantIdAndId(tenantId, accountId)
            ?: throw BusinessException(ErrorCode.TRADE_STATEMENT_PARTY_INVALID)
        return TradeStatementPartySnapshot(
            partyType = ACCOUNT,
            accountId = account.id,
            legalName = account.name,
            registrationNo = account.businessRegistrationNumber,
            businessType = account.businessType,
            businessItem = account.businessItem,
            representativeName = account.representativeName,
            address = joinAddress(account.postalCode, account.addressLine1, account.addressLine2),
        )
    }

    @Transactional(readOnly = true)
    fun accountSaleSeller(tenantId: UUID, salesRepUserId: UUID): TradeStatementPartySnapshot {
        val tenant = tenantRepository.findById(tenantId).orElseThrow {
            BusinessException(ErrorCode.TENANT_NOT_FOUND)
        }
        return when (tenant.accountSaleStatementSellerMode) {
            SALES_REP -> salesRep(tenantId, salesRepUserId)
            TENANT -> tenant(tenantId)
            else -> throw BusinessException(ErrorCode.TRADE_STATEMENT_PARTY_INVALID)
        }
    }

    private fun joinAddress(vararg parts: String?): String? = parts
        .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
        .joinToString(" ")
        .takeIf(String::isNotBlank)

    private companion object {
        const val SUPPLIER = "supplier"
        const val TENANT = "tenant"
        const val SALES_REP = "sales_rep"
        const val ACCOUNT = "account"
    }
}

data class TradeStatementPartySnapshot(
    val partyType: String,
    val tenantId: UUID? = null,
    val supplierId: UUID? = null,
    val accountId: UUID? = null,
    val salesRepUserId: UUID? = null,
    val legalName: String,
    val registrationNo: String?,
    val businessType: String?,
    val businessItem: String?,
    val representativeName: String?,
    val address: String?,
)
