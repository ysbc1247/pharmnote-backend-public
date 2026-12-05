package com.pharmacy.backend.common.dto

data class PageQueryDto(
    val page: Int,
    val size: Int,
    val search: String?,
)
