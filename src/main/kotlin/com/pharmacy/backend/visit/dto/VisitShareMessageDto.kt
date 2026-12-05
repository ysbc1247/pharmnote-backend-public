package com.pharmacy.backend.visit.dto

import java.util.UUID

data class VisitShareMessageDto(
    val visitSessionId: UUID,
    val message: String,
)
