package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableQuery(
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
    val ownerId: UUID? = null,
    val balance: String = "all",
    val channel: String = "all",
    val entryType: String = "all",
    val number: String = "",
    val search: String = "",
    val sort: String = "updated_desc",
    val page: Int = 0,
    val size: Int = 20,
)
