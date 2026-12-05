package com.pharmacy.backend.schedule.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.schedule.dto.CompleteVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.CancelVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.CreateVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.UpdateVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.VisitScheduleDto
import com.pharmacy.backend.schedule.dto.VisitScheduleFilterDto
import com.pharmacy.backend.schedule.entity.VisitScheduleEntity
import com.pharmacy.backend.schedule.mapper.VisitScheduleEntityMapper
import com.pharmacy.backend.schedule.repository.VisitScheduleRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class VisitScheduleService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val visitScheduleRepository: VisitScheduleRepository,
    private val accountRepository: AccountRepository,
    private val visitScheduleEntityMapper: VisitScheduleEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        filter: VisitScheduleFilterDto,
        query: PageQueryDto,
    ): PageResultDto<VisitScheduleDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(
                Sort.Order.asc("scheduledDate"),
                Sort.Order.asc("createdAt"),
                Sort.Order.asc("id"),
            ),
        )
        if (
            filter.fromDate != null &&
            filter.toDate != null &&
            filter.fromDate.isAfter(filter.toDate)
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val ownerUserId = if (actor.role == AuthorizationService.ADMIN_ROLE) {
            filter.ownerUserId
        } else {
            actor.userId
        }
        val page: Page<VisitScheduleEntity> = visitScheduleRepository.searchSchedules(
            tenantId = actor.tenantId,
            ownerUserId = ownerUserId,
            fromDate = filter.fromDate ?: MIN_SCHEDULE_DATE,
            toDate = filter.toDate ?: MAX_SCHEDULE_DATE,
            status = filter.status,
            pageable = pageable,
        )
        return PageResultDto(
            items = page.content.map(visitScheduleEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional
    fun create(command: CreateVisitScheduleCommandDto): VisitScheduleDto {
        val account = getAuthorizedAccount(command.actor, command.accountId)
        visitScheduleRepository.findByTenantIdAndAccountIdAndStatus(
            command.actor.tenantId,
            command.accountId,
            SCHEDULED,
        )?.let { throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE) }
        val now = clock.instant()
        val schedule = VisitScheduleEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            accountId = account.id,
            ownerUserId = account.ownerUserId,
            scheduledDate = command.scheduledDate,
            note = normalize(command.note),
            status = SCHEDULED,
            completionType = null,
            completedAt = null,
            completedByUserId = null,
            salesTransactionId = null,
            cancellationReason = null,
            cancelledAt = null,
            cancelledByUserId = null,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(schedule)
        audit(command.actor, BusinessAuditAction.VISIT_SCHEDULE_CREATED, schedule.id)
        return visitScheduleEntityMapper.toDto(schedule)
    }

    @Transactional
    fun createBulk(commands: List<CreateVisitScheduleCommandDto>): List<VisitScheduleDto> {
        if (
            commands.isEmpty() ||
            commands.size > MAX_BULK_SCHEDULES ||
            commands.map { it.accountId }.distinct().size != commands.size ||
            commands.map { it.actor.tenantId }.distinct().size != 1 ||
            commands.map { it.actor.userId }.distinct().size != 1
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        // Authorize the complete batch before mutating an existing schedule.
        val actor = commands.first().actor
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val accounts = accountRepository.findAllByTenantIdAndIdIn(actor.tenantId, commands.map { it.accountId })
            .associateBy { it.id }
        commands.forEach { command ->
            val account = accounts[command.accountId] ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
            authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        }
        return commands.map { command ->
            val existing = visitScheduleRepository.findByTenantIdAndAccountIdAndStatus(
                command.actor.tenantId,
                command.accountId,
                SCHEDULED,
            )
            if (existing != null) {
                val normalizedNote = normalize(command.note)
                if (existing.scheduledDate != command.scheduledDate || existing.note != normalizedNote) {
                    existing.scheduledDate = command.scheduledDate
                    existing.note = normalizedNote
                    existing.updatedByUserId = command.actor.userId
                    existing.updatedAt = clock.instant()
                    audit(command.actor, BusinessAuditAction.VISIT_SCHEDULE_UPDATED, existing.id)
                }
                visitScheduleEntityMapper.toDto(existing)
            } else {
                create(command)
            }
        }
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, scheduleId: UUID): VisitScheduleDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val schedule = visitScheduleRepository.findByTenantIdAndId(actor.tenantId, scheduleId)
            ?: throw BusinessException(ErrorCode.VISIT_SCHEDULE_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, schedule.ownerUserId)
        return visitScheduleEntityMapper.toDto(schedule)
    }

    @Transactional
    fun update(command: UpdateVisitScheduleCommandDto): VisitScheduleDto {
        val schedule = getAuthorizedSchedule(command.actor, command.scheduleId)
        if (schedule.status != SCHEDULED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        schedule.scheduledDate = command.scheduledDate
        schedule.note = normalize(command.note)
        schedule.updatedByUserId = command.actor.userId
        schedule.updatedAt = clock.instant()
        audit(command.actor, BusinessAuditAction.VISIT_SCHEDULE_UPDATED, schedule.id)
        return visitScheduleEntityMapper.toDto(schedule)
    }

    @Transactional
    fun complete(command: CompleteVisitScheduleCommandDto): VisitScheduleDto {
        return completeSchedule(
            actor = command.actor,
            scheduleId = command.scheduleId,
            completionType = MANUAL,
            salesTransactionId = null,
        )
    }

    @Transactional
    fun completeAutomatically(
        actor: ActorDto,
        scheduleId: UUID,
        salesTransactionId: UUID?,
    ): VisitScheduleDto = completeSchedule(
        actor = actor,
        scheduleId = scheduleId,
        completionType = AUTOMATIC,
        salesTransactionId = salesTransactionId,
    )

    @Transactional
    fun cancel(command: CancelVisitScheduleCommandDto): VisitScheduleDto {
        val schedule = getAuthorizedSchedule(command.actor, command.scheduleId)
        if (schedule.status != SCHEDULED || normalize(command.reason) == null) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        schedule.status = CANCELLED
        schedule.cancellationReason = command.reason.trim()
        schedule.cancelledAt = now
        schedule.cancelledByUserId = command.actor.userId
        schedule.updatedByUserId = command.actor.userId
        schedule.updatedAt = now
        audit(command.actor, BusinessAuditAction.VISIT_SCHEDULE_CANCELLED, schedule.id)
        return visitScheduleEntityMapper.toDto(schedule)
    }

    @Transactional(readOnly = true)
    fun listAccountHistory(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<VisitScheduleDto> {
        getAuthorizedAccount(actor, accountId)
        val page = visitScheduleRepository.findAllByTenantIdAndAccountId(
            actor.tenantId,
            accountId,
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "scheduledDate", "id"),
            ),
        )
        return PageResultDto(
            items = page.content.map(visitScheduleEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun today(actor: ActorDto, query: PageQueryDto): PageResultDto<VisitScheduleDto> {
        val tenant = tenantService.getActiveTenant(actor.tenantId)
        return list(
            actor,
            VisitScheduleFilterDto(
                fromDate = LocalDate.now(clock.withZone(java.time.ZoneId.of(tenant.timezone))),
                toDate = LocalDate.now(clock.withZone(java.time.ZoneId.of(tenant.timezone))),
                ownerUserId = null,
                status = null,
            ),
            query,
        )
    }

    private fun completeSchedule(
        actor: ActorDto,
        scheduleId: UUID,
        completionType: String,
        salesTransactionId: UUID?,
    ): VisitScheduleDto {
        val schedule = getAuthorizedSchedule(actor, scheduleId)
        if (schedule.status != SCHEDULED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        schedule.status = COMPLETED
        schedule.completionType = completionType
        schedule.completedAt = now
        schedule.completedByUserId = actor.userId
        schedule.salesTransactionId = salesTransactionId
        schedule.updatedByUserId = actor.userId
        schedule.updatedAt = now
        audit(actor, BusinessAuditAction.VISIT_SCHEDULE_COMPLETED, schedule.id)
        return visitScheduleEntityMapper.toDto(schedule)
    }

    private fun getAuthorizedSchedule(actor: ActorDto, scheduleId: UUID): VisitScheduleEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val schedule = visitScheduleRepository.findForUpdate(actor.tenantId, scheduleId)
            ?: throw BusinessException(ErrorCode.VISIT_SCHEDULE_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, schedule.ownerUserId)
        return schedule
    }

    private fun getAuthorizedAccount(actor: ActorDto, accountId: UUID) =
        accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?.also {
                authorizationService.requireAnyRole(
                    actor,
                    AuthorizationService.ADMIN_ROLE,
                    AuthorizationService.SALES_REP_ROLE,
                )
                authorizationService.requireOwnerOrAdmin(actor, it.ownerUserId)
            }
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "visit_schedule",
                entityId = entityId,
            ),
        )
    }

    private companion object {
        val MIN_SCHEDULE_DATE: LocalDate = LocalDate.of(1970, 1, 1)
        val MAX_SCHEDULE_DATE: LocalDate = LocalDate.of(9999, 12, 31)
        const val SCHEDULED = "scheduled"
        const val COMPLETED = "completed"
        const val CANCELLED = "cancelled"
        const val AUTOMATIC = "automatic"
        const val MANUAL = "manual"
        const val MAX_BULK_SCHEDULES = 100
    }
}
