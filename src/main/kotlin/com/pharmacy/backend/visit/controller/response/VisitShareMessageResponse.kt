package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitShareMessageDto
import java.util.UUID

data class VisitShareMessageResponse(
    val visitSessionId: UUID,
    val message: String,
) {
    companion object {
        fun from(dto: VisitShareMessageDto): VisitShareMessageResponse =
            VisitShareMessageResponse(
                visitSessionId = dto.visitSessionId,
                message = dto.message,
            )
    }
}
