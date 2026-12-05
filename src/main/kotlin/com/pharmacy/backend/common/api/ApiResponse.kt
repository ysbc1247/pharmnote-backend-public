package com.pharmacy.backend.common.api

import com.pharmacy.backend.common.web.CorrelationIdHolder

data class ApiResponse<T>(
    val data: T,
    val meta: ApiPageMeta? = null,
    val correlationId: String,
) {
    companion object {
        fun <T> success(data: T): ApiResponse<T> = ApiResponse(
            data = data,
            correlationId = CorrelationIdHolder.getRequired(),
        )

        fun <T> page(data: T, meta: ApiPageMeta): ApiResponse<T> = ApiResponse(
            data = data,
            meta = meta,
            correlationId = CorrelationIdHolder.getRequired(),
        )
    }
}
