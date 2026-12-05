package com.pharmacy.backend.schedule.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.schedule.controller.request.CreateVisitScheduleRequest
import com.pharmacy.backend.schedule.controller.request.BulkCreateVisitSchedulesRequest
import com.pharmacy.backend.schedule.controller.request.CancelVisitScheduleRequest
import com.pharmacy.backend.schedule.controller.request.UpdateVisitScheduleRequest
import com.pharmacy.backend.schedule.controller.response.VisitScheduleResponse
import com.pharmacy.backend.schedule.dto.CompleteVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.CancelVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.CreateVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.UpdateVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.VisitScheduleFilterDto
import com.pharmacy.backend.schedule.facade.VisitScheduleFacade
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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import io.swagger.v3.oas.annotations.Operation

@Validated
@RestController
@RequestMapping("/api/v1/visit-schedules")
class VisitScheduleController(
    private val visitScheduleFacade: VisitScheduleFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping
    @Operation(operationId = "listVisitSchedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) visitDate: LocalDate?,
        @RequestParam(required = false) fromDate: LocalDate?,
        @RequestParam(required = false) toDate: LocalDate?,
        @RequestParam(required = false) ownerUserId: UUID?,
        @RequestParam(required = false) status: String?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<VisitScheduleResponse>>> {
        val result = visitScheduleFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            filter = VisitScheduleFilterDto(
                fromDate = visitDate ?: fromDate,
                toDate = visitDate ?: toDate,
                ownerUserId = ownerUserId,
                status = status,
            ),
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(VisitScheduleResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @PostMapping
    @Operation(operationId = "createVisitSchedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateVisitScheduleRequest,
    ): ResponseEntity<ApiResponse<VisitScheduleResponse>> {
        val schedule = visitScheduleFacade.create(
            CreateVisitScheduleCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = request.accountId,
                scheduledDate = request.scheduledDate,
                note = request.note,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(VisitScheduleResponse.from(schedule)))
    }

    @PostMapping("/bulk")
    @Operation(operationId = "bulkCreateVisitSchedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun createBulk(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: BulkCreateVisitSchedulesRequest,
    ): ResponseEntity<ApiResponse<List<VisitScheduleResponse>>> {
        val actor = jwtActorResolver.resolve(authentication)
        val schedules = visitScheduleFacade.createBulk(
            request.items.map { item ->
                CreateVisitScheduleCommandDto(
                    actor = actor,
                    accountId = item.accountId,
                    scheduledDate = item.scheduledDate,
                    note = item.note,
                )
            },
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse.success(schedules.map(VisitScheduleResponse::from)),
        )
    }

    @GetMapping("/{scheduleId}")
    @Operation(operationId = "getVisitSchedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable scheduleId: UUID,
    ): ResponseEntity<ApiResponse<VisitScheduleResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitScheduleResponse.from(
                visitScheduleFacade.get(
                    jwtActorResolver.resolve(authentication),
                    scheduleId,
                ),
            ),
        ),
    )

    @PutMapping("/{scheduleId}")
    @Operation(operationId = "updateVisitSchedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable scheduleId: UUID,
        @Valid @RequestBody request: UpdateVisitScheduleRequest,
    ): ResponseEntity<ApiResponse<VisitScheduleResponse>> {
        val schedule = visitScheduleFacade.update(
            UpdateVisitScheduleCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                scheduleId = scheduleId,
                scheduledDate = request.scheduledDate,
                note = request.note,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitScheduleResponse.from(schedule)))
    }

    @PostMapping("/{scheduleId}/completion")
    @Operation(operationId = "completeVisitSchedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun complete(
        authentication: JwtAuthenticationToken,
        @PathVariable scheduleId: UUID,
    ): ResponseEntity<ApiResponse<VisitScheduleResponse>> {
        val schedule = visitScheduleFacade.complete(
            CompleteVisitScheduleCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                scheduleId = scheduleId,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitScheduleResponse.from(schedule)))
    }

    @PostMapping("/{scheduleId}/cancellation")
    @Operation(operationId = "cancelVisitSchedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun cancel(
        authentication: JwtAuthenticationToken,
        @PathVariable scheduleId: UUID,
        @Valid @RequestBody request: CancelVisitScheduleRequest,
    ): ResponseEntity<ApiResponse<VisitScheduleResponse>> {
        val schedule = visitScheduleFacade.cancel(
            CancelVisitScheduleCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                scheduleId = scheduleId,
                reason = request.reason,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitScheduleResponse.from(schedule)))
    }

    @GetMapping("/today")
    @Operation(operationId = "listTodayVisitSchedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun today(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<VisitScheduleResponse>>> = pageResponse(
        visitScheduleFacade.today(
            jwtActorResolver.resolve(authentication),
            PageQueryDto(page, size, null),
        ),
    )

    @GetMapping("/accounts/{accountId}")
    @Operation(operationId = "listAccountVisitSchedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun accountHistory(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<VisitScheduleResponse>>> = pageResponse(
        visitScheduleFacade.listAccountHistory(
            jwtActorResolver.resolve(authentication),
            accountId,
            PageQueryDto(page, size, null),
        ),
    )

    private fun pageResponse(
        result: com.pharmacy.backend.common.dto.PageResultDto<com.pharmacy.backend.schedule.dto.VisitScheduleDto>,
    ): ResponseEntity<ApiResponse<List<VisitScheduleResponse>>> = ResponseEntity.ok(
        ApiResponse.page(
            data = result.items.map(VisitScheduleResponse::from),
            meta = ApiPageMeta(
                page = result.page,
                size = result.size,
                totalElements = result.totalElements,
                totalPages = result.totalPages,
            ),
        ),
    )
}
