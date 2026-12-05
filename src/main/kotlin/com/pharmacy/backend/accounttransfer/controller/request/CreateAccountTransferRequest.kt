package com.pharmacy.backend.accounttransfer.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import jakarta.validation.constraints.Pattern
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class CreateAccountTransferRequest(
    val accountId: UUID,
    val toOwnerUserId: UUID,

    @field:NotBlank(message = "{validation.reason.required}")
    @field:Size(max = 500, message = "{validation.reason.size}")
    val reason: String?,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,

    @field:Pattern(regexp = "[a-f0-9]{64}")
    @field:Schema(description = "새 이관은 최근 preview의 versionToken 필수; 이전 이관의 원문 재시도만 null 허용")
    val versionToken: String? = null,
)
