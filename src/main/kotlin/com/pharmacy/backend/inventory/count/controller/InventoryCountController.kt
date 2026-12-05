package com.pharmacy.backend.inventory.count.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.inventory.count.controller.request.InventoryCountRequest
import com.pharmacy.backend.inventory.count.controller.response.InventoryCountBatchResponse
import com.pharmacy.backend.inventory.count.controller.response.InventoryCountProductResponse
import com.pharmacy.backend.inventory.count.dto.InventoryCountCommandDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountHistoryQueryDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountLineCommandDto
import com.pharmacy.backend.inventory.count.service.InventoryCountService
import com.pharmacy.backend.inventory.controller.response.StockLocationResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.LocalDate
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/inventory")
class InventoryCountController(
    private val inventoryCountService: InventoryCountService,
    private val jwtActorResolver: JwtActorResolver,
) {
    @GetMapping("/count-locations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listCountLocations(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<List<StockLocationResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            inventoryCountService.listCountLocations(jwtActorResolver.resolve(authentication))
                .map(StockLocationResponse::from),
        ),
    )

    @GetMapping("/locations/{stockLocationId}/count-products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listCountProducts(
        authentication: JwtAuthenticationToken,
        @PathVariable stockLocationId: UUID,
        @RequestParam mode: String,
        @RequestParam(required = false) supplierId: String?,
    ): ResponseEntity<ApiResponse<List<InventoryCountProductResponse>>> {
        val products = inventoryCountService.listCountProducts(
            actor = jwtActorResolver.resolve(authentication),
            stockLocationId = stockLocationId,
            mode = mode,
            supplierId = supplierId,
        )
        return ResponseEntity.ok(
            ApiResponse.success(products.map(InventoryCountProductResponse::from)),
        )
    }

    @PostMapping("/locations/{stockLocationId}/counts")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun count(
        authentication: JwtAuthenticationToken,
        @PathVariable stockLocationId: UUID,
        @Valid @RequestBody request: InventoryCountRequest,
    ): ResponseEntity<ApiResponse<InventoryCountBatchResponse>> {
        val batch = inventoryCountService.count(
            InventoryCountCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                stockLocationId = stockLocationId,
                operationType = request.operationType,
                idempotencyKey = request.idempotencyKey,
                confirmedLines = request.confirmedLines.map { line ->
                    InventoryCountLineCommandDto(
                        productVariantId = line.productVariantId,
                        countedQuantity = line.countedQuantity,
                        stockVersion = line.stockVersion,
                        unitCostSnapshot = line.unitCostSnapshot,
                    )
                },
                note = request.note,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse.success(InventoryCountBatchResponse.from(batch, includeLines = false)),
        )
    }

    @GetMapping("/count-history")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun history(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) locationType: String?,
        @RequestParam(required = false) stockLocationId: UUID?,
        @RequestParam(required = false) from: LocalDate?,
        @RequestParam(required = false) to: LocalDate?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<InventoryCountBatchResponse>>> {
        val result = inventoryCountService.history(
            InventoryCountHistoryQueryDto(
                actor = jwtActorResolver.resolve(authentication),
                locationType = locationType,
                stockLocationId = stockLocationId,
                from = from,
                to = to,
                page = page,
                size = size,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map { InventoryCountBatchResponse.from(it, includeLines = true) },
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/count-history/{batchId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun detail(
        authentication: JwtAuthenticationToken,
        @PathVariable batchId: UUID,
    ): ResponseEntity<ApiResponse<InventoryCountBatchResponse>> {
        val batch = inventoryCountService.detail(
            actor = jwtActorResolver.resolve(authentication),
            batchId = batchId,
        )
        return ResponseEntity.ok(
            ApiResponse.success(InventoryCountBatchResponse.from(batch, includeLines = true)),
        )
    }
}
