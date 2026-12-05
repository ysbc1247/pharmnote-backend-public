package com.pharmacy.backend.supply.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate
import java.util.UUID

data class CreateInternalSupplyDraftCommandDto(
    val actor: ActorDto,
    val supplyDate: LocalDate,
    val lines: List<InternalSupplyLineCommandDto>,
    val note: String?,
    val idempotencyKey: String,
)

data class UpdateInternalSupplyDraftCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val expectedVersion: Long,
    val supplyDate: LocalDate,
    val lines: List<InternalSupplyLineCommandDto>,
    val note: String?,
)

data class InternalSupplyStateCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val expectedVersion: Long,
    val idempotencyKey: String,
)

data class SubmitInternalSupplyCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val expectedVersion: Long,
    val idempotencyKey: String,
    val negativeStockConfirmed: Boolean = false,
    val negativeStockReasonCode: String? = null,
    val negativeStockReasonDetail: String? = null,
)

data class ReturnInternalSupplyCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val expectedVersion: Long,
    val idempotencyKey: String,
    val reason: String,
)

data class UpdateCentralSupplyConfigCommandDto(
    val actor: ActorDto,
    val releaseMode: String,
    val expectedVersion: Long,
    val reason: String,
)
