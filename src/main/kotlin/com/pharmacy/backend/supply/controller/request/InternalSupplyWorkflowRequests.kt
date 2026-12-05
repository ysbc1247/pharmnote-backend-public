package com.pharmacy.backend.supply.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class UpdateInternalSupplyDraftRequest(
    val supplyDate: LocalDate,
    @field:NotEmpty
    @field:Size(max = 100)
    @field:Valid
    val lines: List<InternalSupplyLineRequest>,
    @field:Size(max = 1000)
    val note: String?,
)

data class PostInternalSupplyRequest(
    val negativeStockConfirmed: Boolean = false,
    @field:Size(max = 30)
    val negativeStockReasonCode: String? = null,
    @field:Size(max = 500)
    val negativeStockReasonDetail: String? = null,
)

data class ReturnInternalSupplyRequest(
    @field:NotBlank
    @field:Size(max = 1000)
    val reason: String,
)

data class UpdateCentralSupplyConfigRequest(
    @field:NotBlank
    val releaseMode: String,
    @field:NotBlank
    @field:Size(max = 1000)
    val reason: String,
)
