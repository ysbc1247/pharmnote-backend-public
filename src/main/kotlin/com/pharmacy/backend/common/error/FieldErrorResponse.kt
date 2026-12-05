package com.pharmacy.backend.common.error

data class FieldErrorResponse(
    val field: String,
    val message: String,
)
