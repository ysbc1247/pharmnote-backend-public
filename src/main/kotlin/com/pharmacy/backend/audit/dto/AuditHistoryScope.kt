package com.pharmacy.backend.audit.dto

import java.util.UUID

sealed interface AuditHistoryScope {
    data object Global : AuditHistoryScope
    data class Product(val id: UUID) : AuditHistoryScope
    data class User(val id: UUID) : AuditHistoryScope
}
