package com.pharmacy.backend.catalog.controller.response

import java.util.UUID
import com.pharmacy.backend.catalog.dto.CatalogDeletionBlockerDto

data class CatalogDeletionBlockerResponse(
    val code: String,
    val message: String,
) {
    companion object {
        fun from(dto: CatalogDeletionBlockerDto) = CatalogDeletionBlockerResponse(
            code = dto.code,
            message = dto.message,
        )
    }
}
