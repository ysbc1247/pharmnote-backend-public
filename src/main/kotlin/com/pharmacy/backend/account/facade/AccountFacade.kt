package com.pharmacy.backend.account.facade

import com.pharmacy.backend.account.dto.AccountDto
import com.pharmacy.backend.account.dto.AccountCurrentMonthSalesDto
import com.pharmacy.backend.account.dto.AccountFinancialSummaryPageDto
import com.pharmacy.backend.account.dto.AccountFinancialSummaryQueryDto
import com.pharmacy.backend.account.dto.AccountProductMappingDto
import com.pharmacy.backend.account.dto.CreateAccountCommandDto
import com.pharmacy.backend.account.dto.RecommendedPriceDto
import com.pharmacy.backend.account.dto.UpdateAccountCommandDto
import com.pharmacy.backend.account.dto.UpsertAccountProductCommandDto
import com.pharmacy.backend.account.service.AccountService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class AccountFacade(
    private val accountService: AccountService,
) {
    fun listFinancialSummaries(
        query: AccountFinancialSummaryQueryDto,
    ): AccountFinancialSummaryPageDto = accountService.listFinancialSummaries(query)

    fun list(actor: ActorDto, query: PageQueryDto): PageResultDto<AccountDto> =
        accountService.list(actor, query)

    fun get(actor: ActorDto, accountId: UUID): AccountDto =
        accountService.get(actor, accountId)

    fun getCurrentMonthSales(
        actor: ActorDto,
        accountId: UUID,
    ): AccountCurrentMonthSalesDto = accountService.getCurrentMonthSales(actor, accountId)

    fun listProducts(actor: ActorDto, accountId: UUID): List<AccountProductMappingDto> =
        accountService.listProducts(actor, accountId)

    fun getProduct(
        actor: ActorDto,
        accountId: UUID,
        productId: UUID,
    ): AccountProductMappingDto = accountService.getProduct(actor, accountId, productId)

    fun create(command: CreateAccountCommandDto): AccountDto =
        accountService.create(command)

    fun update(command: UpdateAccountCommandDto): AccountDto =
        accountService.update(command)

    fun changeStatus(
        actor: ActorDto,
        accountId: UUID,
        status: String,
        reason: String,
    ): AccountDto = accountService.changeStatus(actor, accountId, status, reason)

    fun upsertProduct(
        command: UpsertAccountProductCommandDto,
    ): AccountProductMappingDto = accountService.upsertProduct(command)

    fun upsertProducts(
        commands: List<UpsertAccountProductCommandDto>,
    ): List<AccountProductMappingDto> = accountService.upsertProducts(commands)

    fun recommendPrice(
        actor: ActorDto,
        accountId: UUID,
        productId: UUID,
        includeAccountMapping: Boolean = true,
    ): RecommendedPriceDto = accountService.recommendPrice(actor, accountId, productId, includeAccountMapping)
}
