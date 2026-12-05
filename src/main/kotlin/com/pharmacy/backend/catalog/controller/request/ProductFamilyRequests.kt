package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

data class ProductFamilyChildRequest(
    val productId: UUID,
    @field:Min(0)
    val displayOrder: Int,
)

data class CreateProductFamilyRequest(
    @field:Size(max = 50)
    val familyCode: String?,
    @field:NotBlank
    @field:Size(max = 160)
    val name: String,
    val categoryId: UUID?,
    @field:Min(0)
    val displayOrder: Int,
    val memo: String?,
    val active: Boolean = true,
    @field:Valid
    val products: List<ProductFamilyChildRequest> = emptyList(),
)

data class UpdateProductFamilyRequest(
    @field:Size(max = 50)
    val familyCode: String?,
    @field:NotBlank
    @field:Size(max = 160)
    val name: String,
    val categoryId: UUID?,
    @field:Min(0)
    val displayOrder: Int,
    val memo: String?,
    @field:Min(0)
    val entityVersion: Long,
    @field:NotBlank
    val changeReason: String,
)

data class ReplaceProductFamilyChildrenRequest(
    @field:NotEmpty
    @field:Valid
    val products: List<ProductFamilyChildRequest>,
    @field:Min(0)
    val entityVersion: Long,
    @field:NotBlank
    val changeReason: String,
)

data class DeactivateProductFamilyRequest(
    @field:Min(0)
    val entityVersion: Long,
    @field:NotBlank
    val changeReason: String,
)
