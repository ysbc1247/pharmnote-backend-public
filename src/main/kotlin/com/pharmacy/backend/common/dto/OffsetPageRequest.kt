package com.pharmacy.backend.common.dto

import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort

/** Bounds a query when a response page crosses two ordered aggregate streams. */
data class OffsetPageRequest(
    private val rowOffset: Long,
    private val limit: Int,
    private val ordering: Sort,
) : Pageable {
    init {
        require(rowOffset >= 0 && limit > 0)
    }

    override fun getPageNumber(): Int = (rowOffset / limit).toInt()
    override fun getPageSize(): Int = limit
    override fun getOffset(): Long = rowOffset
    override fun getSort(): Sort = ordering
    override fun hasPrevious(): Boolean = rowOffset > 0
    override fun next(): Pageable = copy(rowOffset = rowOffset + limit)
    override fun previousOrFirst(): Pageable = copy(rowOffset = (rowOffset - limit).coerceAtLeast(0))
    override fun first(): Pageable = copy(rowOffset = 0)
    override fun withPage(pageNumber: Int): Pageable = copy(rowOffset = pageNumber.toLong() * limit)
}
