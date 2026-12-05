package com.pharmacy.backend.inventory.count.controller

import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.web.CorrelationIdHolder
import com.pharmacy.backend.inventory.count.controller.response.InventoryCountConflictResponse
import com.pharmacy.backend.inventory.count.controller.response.InventoryCountVersionConflictLineResponse
import com.pharmacy.backend.inventory.count.error.InventoryCountVersionConflictException
import java.time.Clock
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(assignableTypes = [InventoryCountController::class])
@Order(Ordered.HIGHEST_PRECEDENCE)
class InventoryCountExceptionHandler(
    private val clock: Clock,
) {
    @ExceptionHandler(InventoryCountVersionConflictException::class)
    fun handleVersionConflict(
        exception: InventoryCountVersionConflictException,
    ): ResponseEntity<InventoryCountConflictResponse> {
        val error = ErrorCode.INVENTORY_COUNT_VERSION_CONFLICT
        return ResponseEntity.status(error.status).body(
            InventoryCountConflictResponse(
                code = error.code,
                message = error.message,
                conflicts = exception.conflicts.map(InventoryCountVersionConflictLineResponse::from),
                correlationId = CorrelationIdHolder.getRequired(),
                retryable = error.retryable,
                occurredAt = clock.instant(),
            ),
        )
    }
}
