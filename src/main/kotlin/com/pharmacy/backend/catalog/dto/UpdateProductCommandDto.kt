package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpdateProductCommandDto(
    val actor: ActorDto,
    val productId: UUID,
    val code: String?,
    val name: String,
    val productNameAbbr: String?,
    val manufacturerName: String?,
    val categoryId: UUID,
    val productFamilyId: UUID?,
    val familyDisplayOrder: Int?,
    val taxType: String,
    val status: String,
    val versionToken: Long,
    val changeReason: String,
    val memo: String? = null,
)
