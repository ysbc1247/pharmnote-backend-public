package com.pharmacy.backend.common.error

class BusinessException(
    val errorCode: ErrorCode,
    cause: Throwable? = null,
    val publicMessage: String? = null,
) : RuntimeException(errorCode.code, cause)
