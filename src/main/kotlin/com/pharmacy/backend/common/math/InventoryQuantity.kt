package com.pharmacy.backend.common.math

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode

/** Reject unrepresentable base quantities before they reach accounting snapshots. */
fun inventoryQuantity(value: Long): Int {
    if (value !in 0..Int.MAX_VALUE.toLong()) {
        throw BusinessException(ErrorCode.VALIDATION_FAILED)
    }
    return value.toInt()
}
