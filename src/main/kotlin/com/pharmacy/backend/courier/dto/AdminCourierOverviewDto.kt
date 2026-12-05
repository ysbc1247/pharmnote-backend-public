package com.pharmacy.backend.courier.dto

import java.time.Instant
import java.time.LocalDate

data class AdminCourierOverviewDto(
    val businessDate: LocalDate,
    val completedFrom: Instant,
    val completedToExclusive: Instant,
    val requestedCount: Long,
    val inReviewCount: Long,
    val completedTodayCount: Long,
    val revisionRequestedCount: Long,
    val stockShortageRequestCount: Long,
)
