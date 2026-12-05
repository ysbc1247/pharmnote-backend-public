package com.pharmacy.backend.account.controller

import com.pharmacy.backend.account.controller.request.CreateAccountRequest
import com.pharmacy.backend.account.controller.request.BulkUpsertAccountProductsRequest
import com.pharmacy.backend.account.controller.request.BulkAccountProductItemRequest
import com.pharmacy.backend.account.controller.request.ChangeAccountStatusRequest
import com.pharmacy.backend.account.controller.request.UpdateAccountRequest
import com.pharmacy.backend.account.controller.request.UpsertAccountProductRequest
import com.pharmacy.backend.account.controller.response.AccountProductMappingResponse
import com.pharmacy.backend.account.controller.response.AccountCurrentMonthSalesResponse
import com.pharmacy.backend.account.controller.response.AccountFinancialSummaryPageResponse
import com.pharmacy.backend.account.controller.response.AccountResponse
import com.pharmacy.backend.account.controller.response.RecommendedPriceResponse
import com.pharmacy.backend.account.dto.CreateAccountCommandDto
import com.pharmacy.backend.account.dto.AccountFinancialSummaryQueryDto
import com.pharmacy.backend.account.dto.UpdateAccountCommandDto
import com.pharmacy.backend.account.dto.UpsertAccountProductCommandDto
import com.pharmacy.backend.account.facade.AccountFacade
import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import java.util.UUID
import java.time.LocalDate
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/accounts")
class AccountController(
    private val accountFacade: AccountFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @Operation(operationId = "listAccountFinancialSummaries")
    @GetMapping("/financial-summaries")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listFinancialSummaries(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) fromDate: LocalDate?,
        @RequestParam(required = false) toDate: LocalDate?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(required = false) sido: String?,
        @RequestParam(required = false) sigungu: String?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "50") @Min(1) @Max(100) limit: Int,
    ): ResponseEntity<ApiResponse<AccountFinancialSummaryPageResponse>> {
        val result = accountFacade.listFinancialSummaries(
            AccountFinancialSummaryQueryDto(
                actor = jwtActorResolver.resolve(authentication),
                fromDate = fromDate,
                toDate = toDate,
                keyword = keyword,
                sido = sido,
                sigungu = sigungu,
                sort = sort,
                cursor = cursor,
                limit = limit,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.success(AccountFinancialSummaryPageResponse.from(result)),
        )
    }

    @Operation(operationId = "listAdminAccounts")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
        @RequestParam(required = false) search: String?,
    ): ResponseEntity<ApiResponse<List<AccountResponse>>> {
        val result = accountFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = search),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(AccountResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @Operation(operationId = "getAdminAccount")
    @GetMapping("/{accountId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
    ): ResponseEntity<ApiResponse<AccountResponse>> {
        val account = accountFacade.get(jwtActorResolver.resolve(authentication), accountId)
        return ResponseEntity.ok(ApiResponse.success(AccountResponse.from(account)))
    }

    @Operation(operationId = "getAccountCurrentMonthSales")
    @GetMapping("/{accountId}/current-month-sales")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getCurrentMonthSales(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
    ): ResponseEntity<ApiResponse<AccountCurrentMonthSalesResponse>> {
        val summary = accountFacade.getCurrentMonthSales(
            jwtActorResolver.resolve(authentication),
            accountId,
        )
        return ResponseEntity.ok(
            ApiResponse.success(AccountCurrentMonthSalesResponse.from(summary)),
        )
    }

    @Operation(operationId = "createAdminAccount")
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateAccountRequest,
    ): ResponseEntity<ApiResponse<AccountResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        val account = accountFacade.create(
            CreateAccountCommandDto(
                actor = actor,
                name = request.name,
                ownerUserId = request.ownerUserId,
                businessRegistrationNumber = request.businessRegistrationNumber,
                pharmacyLicenseNumber = request.pharmacyLicenseNumber,
                businessType = request.businessType,
                businessItem = request.businessItem,
                licenseNumber = request.licenseNumber,
                email = request.email,
                representativeName = request.representativeName,
                primaryContactName = request.primaryContactName,
                phone = request.phone,
                mobilePhone = request.mobilePhone,
                addressLine1 = request.addressLine1,
                addressLine2 = request.addressLine2,
                postalCode = request.postalCode,
                deliveryRecipientName = request.deliveryRecipientName,
                deliveryPhone = request.deliveryPhone,
                deliveryAddressLine1 = request.deliveryAddressLine1,
                deliveryAddressLine2 = request.deliveryAddressLine2,
                deliveryPostalCode = request.deliveryPostalCode,
                usePrimaryContactForDelivery = request.usePrimaryContactForDelivery,
                usePrimaryAddressForDelivery = request.usePrimaryAddressForDelivery,
                visitFrequencyCode = request.visitFrequencyCode,
                defaultPaymentAmount = request.defaultPaymentAmount,
                shareMessageTemplate = request.shareMessageTemplate,
                memo = request.memo,
                creditLimit = request.creditLimit,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(AccountResponse.from(account)))
    }

    @Operation(operationId = "updateAdminAccount")
    @PutMapping("/{accountId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @Valid @RequestBody request: UpdateAccountRequest,
    ): ResponseEntity<ApiResponse<AccountResponse>> {
        val account = accountFacade.update(
            UpdateAccountCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = accountId,
                name = request.name,
                ownerUserId = request.ownerUserId,
                businessRegistrationNumber = request.businessRegistrationNumber,
                pharmacyLicenseNumber = request.pharmacyLicenseNumber,
                businessType = request.businessType,
                businessItem = request.businessItem,
                licenseNumber = request.licenseNumber,
                email = request.email,
                representativeName = request.representativeName,
                primaryContactName = request.primaryContactName,
                phone = request.phone,
                mobilePhone = request.mobilePhone,
                addressLine1 = request.addressLine1,
                addressLine2 = request.addressLine2,
                postalCode = request.postalCode,
                deliveryRecipientName = request.deliveryRecipientName,
                deliveryPhone = request.deliveryPhone,
                deliveryAddressLine1 = request.deliveryAddressLine1,
                deliveryAddressLine2 = request.deliveryAddressLine2,
                deliveryPostalCode = request.deliveryPostalCode,
                usePrimaryContactForDelivery = request.usePrimaryContactForDelivery,
                usePrimaryAddressForDelivery = request.usePrimaryAddressForDelivery,
                visitFrequencyCode = request.visitFrequencyCode,
                defaultPaymentAmount = request.defaultPaymentAmount,
                shareMessageTemplate = request.shareMessageTemplate,
                memo = request.memo,
                creditLimit = request.creditLimit,
                status = request.status,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(AccountResponse.from(account)))
    }

    @Operation(operationId = "updateAccountProductMapping")
    @PutMapping("/{accountId}/products/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun upsertProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: UpsertAccountProductRequest,
    ): ResponseEntity<ApiResponse<AccountProductMappingResponse>> {
        val mapping = accountFacade.upsertProduct(
            UpsertAccountProductCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = accountId,
                productId = productId,
                preferred = request.preferred,
                priceFloor = request.priceFloor,
                accountDefaultPrice = request.accountDefaultPrice,
                note = request.note,
                status = request.status,
                accountSalePriceEffectiveFrom = request.accountSalePriceEffectiveFrom,
                displayOrder = request.displayOrder,
                changeReason = request.changeReason,
                versionToken = request.versionToken,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.success(AccountProductMappingResponse.from(mapping)),
        )
    }

    @Operation(operationId = "listAccountProductMappings")
    @GetMapping("/{accountId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listProducts(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
    ): ResponseEntity<ApiResponse<List<AccountProductMappingResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            accountFacade.listProducts(
                jwtActorResolver.resolve(authentication),
                accountId,
            ).map(AccountProductMappingResponse::from),
        ),
    )

    @Operation(operationId = "getAccountProductMapping")
    @GetMapping("/{accountId}/products/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @PathVariable productId: UUID,
    ): ResponseEntity<ApiResponse<AccountProductMappingResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            AccountProductMappingResponse.from(
                accountFacade.getProduct(
                    jwtActorResolver.resolve(authentication),
                    accountId,
                    productId,
                ),
            ),
        ),
    )

    @Operation(operationId = "createAccountProductMapping")
    @PostMapping("/{accountId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun createProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @Valid @RequestBody request: BulkAccountProductItemRequest,
    ): ResponseEntity<ApiResponse<AccountProductMappingResponse>> {
        val mapping = accountFacade.upsertProduct(
            request.toCommand(jwtActorResolver.resolve(authentication), accountId).copy(createOnly = true),
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse.success(AccountProductMappingResponse.from(mapping)),
        )
    }

    @Operation(operationId = "changeAccountProductPrice")
    @PostMapping("/{accountId}/products/{productId}/price-change")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun changeProductPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: UpsertAccountProductRequest,
    ): ResponseEntity<ApiResponse<AccountProductMappingResponse>> = upsertProductResponse(
        authentication,
        accountId,
        productId,
        request,
    )

    @Operation(operationId = "reactivateAccountProductMapping")
    @PostMapping("/{accountId}/products/{productId}/reactivation")
    @PreAuthorize("hasRole('ADMIN')")
    fun reactivateProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: UpsertAccountProductRequest,
    ): ResponseEntity<ApiResponse<AccountProductMappingResponse>> = upsertProductResponse(
        authentication,
        accountId,
        productId,
        request,
    )

    @Operation(operationId = "changeAdminAccountStatus")
    @PutMapping("/{accountId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun changeStatus(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @Valid @RequestBody request: ChangeAccountStatusRequest,
    ): ResponseEntity<ApiResponse<AccountResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            AccountResponse.from(
                accountFacade.changeStatus(
                    jwtActorResolver.resolve(authentication),
                    accountId,
                    request.status,
                    request.reason,
                ),
            ),
        ),
    )

    @Operation(operationId = "replaceAdminAccountProducts")
    @PutMapping("/{accountId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun upsertProducts(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @Valid @RequestBody request: BulkUpsertAccountProductsRequest,
    ): ResponseEntity<ApiResponse<List<AccountProductMappingResponse>>> {
        val actor = jwtActorResolver.resolve(authentication)
        val mappings = accountFacade.upsertProducts(
            request.products.map { item ->
                UpsertAccountProductCommandDto(
                    actor = actor,
                    accountId = accountId,
                    productId = item.productId,
                    preferred = item.settings.preferred,
                    priceFloor = item.settings.priceFloor,
                    accountDefaultPrice = item.settings.accountDefaultPrice,
                    note = item.settings.note,
                    status = item.settings.status,
                    accountSalePriceEffectiveFrom = item.settings.accountSalePriceEffectiveFrom,
                    displayOrder = item.settings.displayOrder,
                    changeReason = item.settings.changeReason,
                    versionToken = item.settings.versionToken,
                )
            },
        )
        return ResponseEntity.ok(
            ApiResponse.success(mappings.map(AccountProductMappingResponse::from)),
        )
    }

    @Operation(operationId = "getAdminAccountPriceRecommendation")
    @GetMapping("/{accountId}/recent-prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getRecommendedPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @RequestParam productId: UUID,
        @RequestParam(defaultValue = "sale")
        @Pattern(regexp = "sale|return", message = "{validation.lineType.invalid}")
        @Parameter(schema = Schema(allowableValues = ["sale", "return"], defaultValue = "sale"))
        lineType: String,
    ): ResponseEntity<ApiResponse<RecommendedPriceResponse>> {
        val recommendation = accountFacade.recommendPrice(
            actor = jwtActorResolver.resolve(authentication),
            accountId = accountId,
            productId = productId,
            includeAccountMapping = lineType == "sale",
        )
        return ResponseEntity.ok(
            ApiResponse.success(RecommendedPriceResponse.from(recommendation)),
        )
    }

    private fun upsertProductResponse(
        authentication: JwtAuthenticationToken,
        accountId: UUID,
        productId: UUID,
        request: UpsertAccountProductRequest,
    ): ResponseEntity<ApiResponse<AccountProductMappingResponse>> {
        val mapping = accountFacade.upsertProduct(
            UpsertAccountProductCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = accountId,
                productId = productId,
                preferred = request.preferred,
                priceFloor = request.priceFloor,
                accountDefaultPrice = request.accountDefaultPrice,
                note = request.note,
                status = request.status,
                accountSalePriceEffectiveFrom = request.accountSalePriceEffectiveFrom,
                displayOrder = request.displayOrder,
                changeReason = request.changeReason,
                versionToken = request.versionToken,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.success(AccountProductMappingResponse.from(mapping)),
        )
    }

    private fun BulkAccountProductItemRequest.toCommand(
        actor: com.pharmacy.backend.common.security.ActorDto,
        accountId: UUID,
    ) = UpsertAccountProductCommandDto(
        actor = actor,
        accountId = accountId,
        productId = productId,
        preferred = settings.preferred,
        priceFloor = settings.priceFloor,
        accountDefaultPrice = settings.accountDefaultPrice,
        note = settings.note,
        status = settings.status,
        accountSalePriceEffectiveFrom = settings.accountSalePriceEffectiveFrom,
        displayOrder = settings.displayOrder,
        changeReason = settings.changeReason,
        versionToken = settings.versionToken,
    )
}
