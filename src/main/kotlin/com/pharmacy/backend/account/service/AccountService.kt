package com.pharmacy.backend.account.service

import com.pharmacy.backend.common.validation.requireWholeWonProposalPrice
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.dto.AccountDto
import com.pharmacy.backend.account.dto.AccountCurrentMonthSalesDto
import com.pharmacy.backend.account.dto.AccountFinancialSummaryDto
import com.pharmacy.backend.account.dto.AccountFinancialSummaryPageDto
import com.pharmacy.backend.account.dto.AccountFinancialSummaryQueryDto
import com.pharmacy.backend.account.dto.AccountFinancialSummarySort
import com.pharmacy.backend.account.dto.AccountFinancialSummaryTotalsDto
import com.pharmacy.backend.account.dto.AccountProductMappingDto
import com.pharmacy.backend.account.dto.CreateAccountCommandDto
import com.pharmacy.backend.account.dto.PriceCandidateDto
import com.pharmacy.backend.account.dto.RecommendedPriceDto
import com.pharmacy.backend.account.dto.UpdateAccountCommandDto
import com.pharmacy.backend.account.dto.UpsertAccountProductCommandDto
import com.pharmacy.backend.account.entity.AccountEntity
import com.pharmacy.backend.account.entity.AccountProductMappingEntity
import com.pharmacy.backend.account.mapper.AccountEntityMapper
import com.pharmacy.backend.account.repository.AccountProductMappingRepository
import com.pharmacy.backend.account.repository.AccountFinancialSummaryRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.auth.repository.AppUserRoleRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import com.pharmacy.backend.tenant.service.TenantService
import com.pharmacy.backend.tenant.repository.TenantRepository
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.Locale
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccountService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: AccountRepository,
    private val accountFinancialSummaryRepository: AccountFinancialSummaryRepository,
    private val accountProductMappingRepository: AccountProductMappingRepository,
    private val productRepository: ProductRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val salesTransactionHeaderRepository: SalesTransactionHeaderRepository,
    private val appUserRepository: AppUserRepository,
    private val appUserRoleRepository: AppUserRoleRepository,
    private val accountEntityMapper: AccountEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val tenantRepository: TenantRepository,
    private val recommendedSalePriceService: RecommendedSalePriceService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun listFinancialSummaries(
        query: AccountFinancialSummaryQueryDto,
    ): AccountFinancialSummaryPageDto {
        authorizationService.requireAnyRole(
            query.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val tenant = tenantService.getActiveTenant(query.actor.tenantId)
        val zoneId = ZoneId.of(tenant.timezone)
        val businessDate = LocalDate.now(clock.withZone(zoneId))
        val toDate = query.toDate ?: businessDate
        val fromDate = query.fromDate ?: toDate.withDayOfMonth(1)
        if (fromDate > toDate || toDate > businessDate) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val sort = AccountFinancialSummarySort.fromCode(
            query.sort ?: AccountFinancialSummarySort.CURRENT_RECEIVABLE_DESC.code,
        ) ?: throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val offset = decodeCursor(query.cursor)
        val ownerUserId = query.actor.userId.takeIf {
            AuthorizationService.ADMIN_ROLE !in query.actor.roles
        }
        val result = accountFinancialSummaryRepository.find(
            tenantId = query.actor.tenantId,
            ownerUserId = ownerUserId,
            fromDate = fromDate,
            toDate = toDate,
            fromInstant = fromDate.atStartOfDay(zoneId).toInstant(),
            toInstant = toDate.plusDays(1).atStartOfDay(zoneId).toInstant(),
            keyword = normalize(query.keyword),
            sido = normalize(query.sido),
            sigungu = normalize(query.sigungu),
            sort = sort,
            offset = offset,
            limit = query.limit,
        )
        val pageRows = result.rows.take(query.limit)
        return AccountFinancialSummaryPageDto(
            fromDate = fromDate,
            toDate = toDate,
            sort = sort.code,
            items = pageRows.map { row ->
                AccountFinancialSummaryDto(
                    accountId = row.accountId,
                    accountName = row.accountName,
                    netSalesAmount = row.netSalesAmount,
                    collectionAmount = row.collectionAmount,
                    initialReceivableAmount = row.initialReceivableAmount,
                    initialReceivableRegistered = row.initialReceivableRegistered,
                    currentReceivableAmount = row.currentReceivableAmount,
                    currency = tenant.currencyCode,
                    asOfBusinessDate = businessDate,
                )
            },
            totals = AccountFinancialSummaryTotalsDto(
                resultCount = result.totalCount,
                netSalesAmount = result.totalNetSalesAmount,
                collectionAmount = result.totalCollectionAmount,
                currentReceivableAmount = result.totalCurrentReceivableAmount,
                currency = tenant.currencyCode,
                asOfBusinessDate = businessDate,
            ),
            nextCursor = if (result.rows.size > query.limit) {
                encodeCursor(offset + query.limit)
            } else {
                null
            },
        )
    }

    @Transactional(readOnly = true)
    fun list(actor: ActorDto, query: PageQueryDto): PageResultDto<AccountDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val ownerFilter = actor.userId.takeIf {
            actor.role == AuthorizationService.SALES_REP_ROLE
        }
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.ASC, "name", "id"),
        )
        val search = query.search?.trim()?.takeIf(String::isNotBlank)
        val accounts = when {
            ownerFilter != null && search != null -> accountRepository.searchByOwner(
                actor.tenantId,
                ownerFilter,
                search,
                pageable,
            )
            ownerFilter != null -> accountRepository.findAllByTenantIdAndOwnerUserId(
                actor.tenantId,
                ownerFilter,
                pageable,
            )
            search != null -> accountRepository.searchAll(
                actor.tenantId,
                search,
                pageable,
            )
            else -> accountRepository.findAllByTenantId(actor.tenantId, pageable)
        }
        return PageResultDto(
            items = accountDtos(actor.tenantId, accounts.content),
            page = accounts.number,
            size = accounts.size,
            totalElements = accounts.totalElements,
            totalPages = accounts.totalPages,
        )
    }

    private fun accountDtos(tenantId: UUID, accounts: List<AccountEntity>): List<AccountDto> {
        val creators = accounts.map { it.createdByUserId }.distinct().chunked(100)
            .flatMap { appUserRepository.findAllByTenantIdAndIdIn(tenantId, it) }
            .associate { it.id to it.displayName }
        return accounts.map { account ->
            accountEntityMapper.toDto(account).copy(createdByUserName = creators[account.createdByUserId])
        }
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, accountId: UUID): AccountDto {
        val account = getAuthorizedAccount(actor, accountId)
        val mappings = accountProductMappingRepository
            .findAllForAccountInDisplayOrder(actor.tenantId, accountId)
            .map(accountEntityMapper::toDto)
        return accountDtos(account.tenantId, listOf(account)).single().copy(productMappings = mappings)
    }

    @Transactional(readOnly = true)
    fun getCurrentMonthSales(
        actor: ActorDto,
        accountId: UUID,
    ): AccountCurrentMonthSalesDto {
        getAuthorizedAccount(actor, accountId)
        val zoneId = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val month = YearMonth.from(LocalDate.now(clock.withZone(zoneId)))
        val fromInstant = month.atDay(1).atStartOfDay(zoneId).toInstant()
        val toInstant = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant()
        return AccountCurrentMonthSalesDto(
            month = month,
            netSalesAmount = salesTransactionHeaderRepository.sumNetSales(
                tenantId = actor.tenantId,
                accountId = accountId,
                fromInstant = fromInstant,
                toInstant = toInstant,
            ),
        )
    }

    @Transactional(readOnly = true)
    fun listProducts(actor: ActorDto, accountId: UUID): List<AccountProductMappingDto> {
        getAuthorizedAccount(actor, accountId)
        return accountProductMappingRepository
            .findAllForAccountInDisplayOrder(actor.tenantId, accountId)
            .map(accountEntityMapper::toDto)
    }

    @Transactional(readOnly = true)
    fun getProduct(
        actor: ActorDto,
        accountId: UUID,
        productId: UUID,
    ): AccountProductMappingDto {
        getAuthorizedAccount(actor, accountId)
        val mapping = accountProductMappingRepository.findByTenantIdAndAccountIdAndProductId(
            actor.tenantId,
            accountId,
            productId,
        ) ?: throw BusinessException(ErrorCode.ACCOUNT_PRODUCT_NOT_FOUND)
        return accountEntityMapper.toDto(mapping)
    }

    @Transactional
    fun create(command: CreateAccountCommandDto): AccountDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        if (AuthorizationService.ADMIN_ROLE !in command.actor.roles && command.ownerUserId != command.actor.userId) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        requireActiveSalesRep(command.actor.tenantId, command.ownerUserId)
        val phone = normalize(command.phone)
        val mobilePhone = normalize(command.mobilePhone)
        validateContact(phone, mobilePhone)
        validateCreditLimit(command.creditLimit)
        tenantRepository.findForAccountCodeGeneration(command.actor.tenantId)
            ?: throw BusinessException(ErrorCode.TENANT_NOT_FOUND)
        val code = generatedAccountCode(command.actor.tenantId)
        val now = clock.instant()
        val account = AccountEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            code = code,
            name = command.name.trim(),
            ownerUserId = command.ownerUserId,
            businessRegistrationNumber = normalizeRegistrationNumber(
                command.businessRegistrationNumber,
            ),
            pharmacyLicenseNumber = normalize(command.pharmacyLicenseNumber),
            businessType = normalize(command.businessType),
            businessItem = normalize(command.businessItem),
            licenseNumber = normalize(command.licenseNumber),
            email = normalizeEmail(command.email),
            representativeName = normalize(command.representativeName),
            primaryContactName = normalize(command.primaryContactName),
            phone = phone,
            mobilePhone = mobilePhone,
            addressLine1 = normalize(command.addressLine1),
            addressLine2 = normalize(command.addressLine2),
            postalCode = normalize(command.postalCode),
            deliveryRecipientName = normalize(command.deliveryRecipientName),
            deliveryPhone = normalize(command.deliveryPhone),
            deliveryAddressLine1 = normalize(command.deliveryAddressLine1),
            deliveryAddressLine2 = normalize(command.deliveryAddressLine2),
            deliveryPostalCode = normalize(command.deliveryPostalCode),
            usePrimaryContactForDelivery = command.usePrimaryContactForDelivery
                ?: (command.deliveryRecipientName.isNullOrBlank() && command.deliveryPhone.isNullOrBlank()),
            usePrimaryAddressForDelivery = command.usePrimaryAddressForDelivery
                ?: (command.deliveryAddressLine1.isNullOrBlank() && command.deliveryAddressLine2.isNullOrBlank()),
            visitFrequencyCode = normalizeVisitFrequency(command.visitFrequencyCode),
            defaultPaymentAmount = command.defaultPaymentAmount,
            shareMessageTemplate = normalize(command.shareMessageTemplate),
            memo = normalize(command.memo),
            currentReceivableBalance = BigDecimal.ZERO,
            creditLimit = command.creditLimit,
            lastVisitAt = null,
            status = ACTIVE_STATUS,
            receivableVersion = 0,
            active = true,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(account)
        audit(command.actor, BusinessAuditAction.ACCOUNT_CREATED, "account", account.id)
        return accountDtos(account.tenantId, listOf(account)).single()
    }

    @Transactional
    fun update(command: UpdateAccountCommandDto): AccountDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val account = accountRepository.findForUpdate(command.actor.tenantId, command.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(command.actor, account.ownerUserId)
        if (command.status !in ACCOUNT_STATUSES || (AuthorizationService.ADMIN_ROLE !in command.actor.roles && command.status != account.status)) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (command.ownerUserId != account.ownerUserId) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val phone = normalize(command.phone)
        val mobilePhone = normalize(command.mobilePhone)
        validateContact(phone, mobilePhone)
        validateCreditLimit(command.creditLimit)
        account.name = command.name.trim()
        account.businessRegistrationNumber = normalizeRegistrationNumber(
            command.businessRegistrationNumber,
        )
        account.pharmacyLicenseNumber = normalize(command.pharmacyLicenseNumber)
        account.businessType = normalize(command.businessType)
        account.businessItem = normalize(command.businessItem)
        account.licenseNumber = normalize(command.licenseNumber)
        account.email = normalizeEmail(command.email)
        account.representativeName = normalize(command.representativeName)
        account.primaryContactName = normalize(command.primaryContactName)
        account.phone = phone
        account.mobilePhone = mobilePhone
        account.addressLine1 = normalize(command.addressLine1)
        account.addressLine2 = normalize(command.addressLine2)
        account.postalCode = normalize(command.postalCode)
        account.deliveryRecipientName = normalize(command.deliveryRecipientName)
        account.deliveryPhone = normalize(command.deliveryPhone)
        account.deliveryAddressLine1 = normalize(command.deliveryAddressLine1)
        account.deliveryAddressLine2 = normalize(command.deliveryAddressLine2)
        account.deliveryPostalCode = normalize(command.deliveryPostalCode)
        account.usePrimaryContactForDelivery = command.usePrimaryContactForDelivery
            ?: (command.deliveryRecipientName.isNullOrBlank() && command.deliveryPhone.isNullOrBlank())
        account.usePrimaryAddressForDelivery = command.usePrimaryAddressForDelivery
            ?: (command.deliveryAddressLine1.isNullOrBlank() && command.deliveryAddressLine2.isNullOrBlank())
        account.visitFrequencyCode = normalizeVisitFrequency(command.visitFrequencyCode)
        account.defaultPaymentAmount = command.defaultPaymentAmount
        account.shareMessageTemplate = normalize(command.shareMessageTemplate)
        account.memo = normalize(command.memo)
        account.creditLimit = command.creditLimit
        account.status = command.status
        account.active = command.status == ACTIVE_STATUS
        account.updatedByUserId = command.actor.userId
        account.updatedAt = clock.instant()
        audit(command.actor, BusinessAuditAction.ACCOUNT_UPDATED, "account", account.id)
        return accountDtos(account.tenantId, listOf(account)).single()
    }

    @Transactional
    fun changeStatus(
        actor: ActorDto,
        accountId: UUID,
        status: String,
        reason: String,
    ): AccountDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        if (status !in ACCOUNT_STATUSES || reason.isBlank()) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val account = accountRepository.findForUpdate(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        val previous = account.status
        account.status = status
        account.active = status == ACTIVE_STATUS
        account.updatedAt = clock.instant()
        account.updatedByUserId = actor.userId
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = BusinessAuditAction.ACCOUNT_UPDATED.code,
                entityType = "account",
                entityId = account.id,
                metadata = mapOf(
                    "reason" to reason.trim(),
                    "previousStatus" to previous,
                    "newStatus" to status,
                ),
            ),
        )
        return accountDtos(account.tenantId, listOf(account)).single()
    }

    @Transactional
    fun upsertProduct(
        command: UpsertAccountProductCommandDto,
    ): AccountProductMappingDto {
        authorizationService.requireAnyRole(
            command.actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE,
        )
        requireWholeWonProposalPrice(command.accountDefaultPrice)
        if (command.priceFloor != null || command.note != null ||
            command.accountDefaultPrice?.signum() == 0 ||
            (command.accountDefaultPrice == null) != (command.accountSalePriceEffectiveFrom == null) ||
            command.status !in ACCOUNT_STATUSES || (command.displayOrder ?: 0) < 0 ||
            (command.changeReason?.length ?: 0) > 500) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        // The Account lock also serializes ownership transfer and mapping creation.
        val account = accountRepository.findForUpdate(command.actor.tenantId, command.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(command.actor, account.ownerUserId)
        val product = productRepository.findByTenantIdAndId(command.actor.tenantId, command.productId)
            ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        val existingMapping = accountProductMappingRepository.findByTenantIdAndAccountIdAndProductId(
            command.actor.tenantId, command.accountId, command.productId,
        )
        if (existingMapping != null) {
            if (command.createOnly || command.versionToken != existingMapping.updatedAt.toEpochMilli()) {
                throw BusinessException(ErrorCode.CONFLICT)
            }
        } else if (command.versionToken != null) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
        if (command.status == ACTIVE_STATUS && !product.active) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val priceChanged = existingMapping?.accountDefaultPrice?.compareTo(command.accountDefaultPrice ?: BigDecimal.ZERO)
            ?.let { it != 0 || command.accountDefaultPrice == null } ?: (command.accountDefaultPrice != null)
        val dateChanged = existingMapping?.accountSalePriceEffectiveFrom != command.accountSalePriceEffectiveFrom
        val reason = normalize(command.changeReason)
        if ((priceChanged || dateChanged) && reason == null) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val before = existingMapping?.let(::accountProductAuditFields).orEmpty()
        val timestamp = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS)
        // Two committed edits in one clock millisecond must not reuse a version token.
        val now = existingMapping?.let { maxOf(timestamp, it.updatedAt.plusMillis(1)) } ?: timestamp
        val order = command.displayOrder ?: existingMapping?.displayOrder ?: if (command.preferred) 0 else 100
        val mapping = existingMapping?.apply {
            accountDefaultPrice = command.accountDefaultPrice
            accountSalePriceEffectiveFrom = command.accountSalePriceEffectiveFrom
            displayOrder = order
            preferred = order == 0
            status = command.status
            active = command.status == ACTIVE_STATUS
            updatedByUserId = command.actor.userId
            updatedAt = now
        } ?: AccountProductMappingEntity(
            id = UUID.randomUUID(), tenantId = command.actor.tenantId,
            accountId = command.accountId, productId = command.productId,
            preferred = order == 0, priceFloor = null,
            accountDefaultPrice = command.accountDefaultPrice, note = null,
            status = command.status, accountSalePriceEffectiveFrom = command.accountSalePriceEffectiveFrom,
            displayOrder = order, active = command.status == ACTIVE_STATUS,
            createdByUserId = command.actor.userId, updatedByUserId = command.actor.userId,
            createdAt = now, updatedAt = now, entityVersion = now.toEpochMilli(),
        ).also(jpaInsertRepository::insert)
        // Account prices/reasons stay in confidential AUD metadata, outside catalog's safe projection.
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId, actorUserId = command.actor.userId,
                action = BusinessAuditAction.ACCOUNT_PRODUCT_UPSERTED.code,
                entityType = "account_product_mapping", entityId = mapping.id,
                metadata = before.mapKeys { "before_${it.key}" } +
                    accountProductAuditFields(mapping).mapKeys { "after_${it.key}" } +
                    mapOf("accountId" to account.id.toString(), "productId" to product.id.toString()) +
                    listOfNotNull(reason?.let { "reason" to it }).toMap(),
            ),
        )
        return accountEntityMapper.toDto(mapping)
    }

    private fun accountProductAuditFields(mapping: AccountProductMappingEntity): Map<String, String> = mapOf(
        "account_sale_unit_price" to (mapping.accountDefaultPrice?.stripTrailingZeros()?.toPlainString() ?: "null"),
        "account_sale_price_effective_from" to (mapping.accountSalePriceEffectiveFrom?.toString() ?: "null"),
        "display_order" to mapping.displayOrder.toString(),
        "active" to mapping.active.toString(),
    )

    @Transactional
    fun upsertProducts(
        commands: List<UpsertAccountProductCommandDto>,
    ): List<AccountProductMappingDto> {
        if (
            commands.isEmpty() ||
            commands.size > MAX_BULK_PRODUCTS ||
            commands.map { it.accountId }.distinct().size != 1 ||
            commands.map { it.productId }.distinct().size != commands.size
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        return commands.map(::upsertProduct)
    }

    @Transactional(readOnly = true)
    fun recommendPrice(
        actor: ActorDto,
        accountId: UUID,
        productId: UUID,
        includeAccountMapping: Boolean = true,
    ): RecommendedPriceDto {
        getAuthorizedAccount(actor, accountId)
        val selected = recommendedSalePriceService.resolve(
            actor.tenantId,
            accountId,
            setOf(productId),
            includeAccountMapping = includeAccountMapping,
        ).getValue(productId)
        return RecommendedPriceDto(
            accountId = accountId,
            productId = productId,
            recommendedPrice = selected.recommendedPrice,
            source = selected.sourceType,
            candidates = selected.candidates.map {
                PriceCandidateDto(
                    source = it.sourceType,
                    price = it.price,
                    effectiveDate = it.referenceDate,
                )
            },
        )
    }

    private fun getAuthorizedAccount(actor: ActorDto, accountId: UUID): AccountEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        return account
    }

    private fun requireActiveSalesRep(tenantId: UUID, userId: UUID) {
        val user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            ?.takeIf { it.status == ACTIVE_STATUS }
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val isSalesRepresentative =
            user.role == AuthorizationService.SALES_REP_ROLE ||
                appUserRoleRepository.existsByIdTenantIdAndIdUserIdAndIdRoleCode(
                    tenantId,
                    userId,
                    AuthorizationService.SALES_REP_ROLE,
                )
        if (!isSalesRepresentative) throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
    }

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun normalizeRegistrationNumber(value: String?): String? = normalize(value)?.let {
        val normalized = it.replace(Regex("[-\\s]"), "")
        if (!normalized.matches(Regex("\\d{10}"))) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        normalized
    }

    private fun normalizeEmail(value: String?): String? = normalize(value)?.let {
        val normalized = it.lowercase(Locale.ROOT)
        if (normalized.length > 254 || !normalized.matches(EMAIL_PATTERN)) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        normalized
    }

    private fun validateContact(phone: String?, mobilePhone: String?) {
        if (phone == null && mobilePhone == null) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun validateCreditLimit(creditLimit: BigDecimal?) {
        if (
            creditLimit != null &&
            (creditLimit < BigDecimal.ZERO || creditLimit.stripTrailingZeros().scale() > 0)
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun generatedAccountCode(tenantId: UUID): String {
        val next = accountRepository.findMaxGeneratedCodeNumber(tenantId) + 1
        return "ACC-%04d".format(Locale.ROOT, next)
    }

    private fun normalizeVisitFrequency(value: String?): String? = normalize(value)?.also {
        if (it !in VISIT_FREQUENCY_CODES) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun decodeCursor(cursor: String?): Int {
        if (cursor == null) return 0
        val offset = runCatching {
            String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).toInt()
        }.getOrNull()
        if (offset == null || offset < 0) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        return offset
    }

    private fun encodeCursor(offset: Int): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(offset.toString().toByteArray(StandardCharsets.UTF_8))

    private fun audit(
        actor: ActorDto,
        action: BusinessAuditAction,
        entityType: String,
        entityId: UUID,
    ) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = entityType,
                entityId = entityId,
            ),
        )
    }

    private companion object {
        const val ACTIVE_STATUS = "active"
        val ACCOUNT_STATUSES = setOf("active", "inactive")
        val VISIT_FREQUENCY_CODES = setOf("weekly", "twice_monthly", "monthly", "ad_hoc")
        val EMAIL_PATTERN = Regex("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", RegexOption.IGNORE_CASE)
        const val MAX_BULK_PRODUCTS = 100
    }
}
