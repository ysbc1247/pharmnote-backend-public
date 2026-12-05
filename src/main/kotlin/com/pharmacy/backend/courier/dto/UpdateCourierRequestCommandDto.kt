package com.pharmacy.backend.courier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpdateCourierRequestCommandDto(
    val actor: ActorDto,
    val courierRequestId: UUID,
    val lines: List<CourierRequestLineCommandDto>,
    val note: String?,
)
