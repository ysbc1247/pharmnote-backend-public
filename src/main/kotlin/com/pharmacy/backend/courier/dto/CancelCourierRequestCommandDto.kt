package com.pharmacy.backend.courier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CancelCourierRequestCommandDto(
    val actor: ActorDto,
    val courierRequestId: UUID,
    val reason: String,
)
