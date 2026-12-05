package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.dto.CatalogDeletionCandidateDto
import com.pharmacy.backend.catalog.dto.CatalogDeletionDependenciesDto
import java.util.UUID
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.RowCallbackHandler
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.support.TransactionSynchronizationManager

@Repository
class CatalogDeletionRepository(private val jdbc: NamedParameterJdbcTemplate) {
    private val previewSql = ClassPathResource("catalog/deletion-preview.sql").inputStream.bufferedReader().use { it.readText() }

    fun preview(tenantId: UUID, productId: UUID, variantIds: List<UUID>, includeProduct: Boolean): List<CatalogDeletionCandidateDto> {
        check(TransactionSynchronizationManager.isActualTransactionActive())
        // Bound preview compilation cost; PostgreSQL restores this setting at transaction end.
        jdbc.jdbcTemplate.execute("SET LOCAL jit = off")
        return jdbc.query(previewSql, mapOf("tenantId" to tenantId, "productId" to productId,"includeProduct" to includeProduct,
            "variantIds" to variantIds.ifEmpty { listOf(UUID(0, 0)) })) { row, _ ->
            CatalogDeletionCandidateDto(
                row.getString("target_type"), row.getObject("product_id", UUID::class.java),
                row.getObject("product_variant_id", UUID::class.java), row.getString("name"), row.getString("code"),
                row.getBoolean("last_active_variant"), row.getBoolean("active_family_minimum"),
                (row.getArray("blocker_codes").array as Array<*>).map(Any?::toString),
                CatalogDeletionDependenciesDto(row.getLong("variants"),row.getLong("pack_units"),row.getLong("product_prices"),
                    row.getLong("supplier_mappings"),row.getLong("supplier_prices"),row.getLong("account_mappings")),
                row.getString("preview_version"),
            )
        }
    }

    /** Same table/UUID ordering as the snapshot trigger. Re-query after every lock was acquired. */
    fun lockClosure(tenantId: UUID, productId: UUID, variantId: UUID?) {
        scopes(variantId).toSortedMap().forEach { (table, scope) ->
            val id = "${table}_id"
            jdbc.query("SELECT $id FROM $table WHERE tenant_id=:tenantId AND $scope ORDER BY $id FOR UPDATE",
                parameters(tenantId,productId,variantId), RowCallbackHandler { })
        }
    }

    fun deleteMasters(tenantId: UUID, productId: UUID, variantId: UUID?): Int {
        val scopes = scopes(variantId)
        val parameters = parameters(tenantId,productId,variantId)
        var targetCount = 0
        for (table in DELETE_ORDER) {
            val scope = scopes[table] ?: continue
            val count = jdbc.update("DELETE FROM $table WHERE tenant_id=:tenantId AND $scope",parameters)
            if (table == if (variantId == null) "product" else "product_variant") targetCount = count
        }
        return targetCount
    }

    private fun parameters(tenantId: UUID, productId: UUID, variantId: UUID?) =
        mapOf("tenantId" to tenantId,"productId" to productId,"variantId" to variantId)

    private fun scopes(variantId: UUID?): Map<String,String> {
        val variants = "SELECT product_variant_id FROM product_variant WHERE tenant_id=:tenantId AND product_id=:productId" +
            if (variantId != null) " AND product_variant_id=:variantId" else ""
        val result = linkedMapOf(
            "product_pack_unit" to "product_variant_id IN ($variants)",
            "product_variant" to ("product_id=:productId" + if (variantId != null) " AND product_variant_id=:variantId" else ""),
        )
        if (variantId == null) result.putAll(mapOf(
            "account_product_mapping" to "product_id=:productId",
            "product_price" to "product_id=:productId",
            "supplier_product_price" to "supplier_product_id IN (SELECT supplier_product_id FROM supplier_product WHERE tenant_id=:tenantId AND product_id=:productId)",
            "supplier_product" to "product_id=:productId",
            "product" to "product_id=:productId",
        ))
        return result
    }

    companion object {
        private val DELETE_ORDER = listOf("supplier_product_price","supplier_product","account_product_mapping","product_price","product_pack_unit","product_variant","product")
    }
}
