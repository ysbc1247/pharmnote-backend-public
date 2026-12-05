package com.pharmacy.backend.common.api

data class ApiPageMeta(
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)
