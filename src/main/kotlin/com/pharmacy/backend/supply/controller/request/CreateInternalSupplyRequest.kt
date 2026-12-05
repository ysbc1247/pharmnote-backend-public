package com.pharmacy.backend.supply.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class CreateInternalSupplyRequest(
    val supplyDate: LocalDate,

    @field:NotEmpty(message = "{validation.lines.required}")
    @field:Size(max = 100)
    @field:Valid
    val lines: List<InternalSupplyLineRequest>,

    @field:Size(max = 1000, message = "{validation.transactionNote.size}")
    val note: String?,

)
