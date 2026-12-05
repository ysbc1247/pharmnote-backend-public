package com.pharmacy.backend.supply.controller.request

import com.pharmacy.backend.supply.dto.InternalReceivableQuery
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableQueryRequest(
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
) {
    fun toDto() = InternalReceivableQuery(
        fromDate = fromDate,
        toDate = toDate,
        ownerId = ownerId,
        balance = balance,
        channel = channel,
        entryType = entryType,
        number = number,
        search = search,
        sort = sort,
        page = page,
        size = size,
    )
}
