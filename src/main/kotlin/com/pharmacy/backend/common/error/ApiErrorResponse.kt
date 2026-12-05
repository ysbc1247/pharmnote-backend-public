package com.pharmacy.backend.common.error

import java.time.Instant

data class ApiErrorResponse(
    val code: String,
    val message: String,
    val detail: String?,
    val fieldErrors: List<FieldErrorResponse>,
    val correlationId: String,
    val retryable: Boolean,
    val occurredAt: Instant,
)
