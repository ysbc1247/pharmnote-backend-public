package com.pharmacy.backend.reporting.repository

import com.pharmacy.backend.reporting.dto.InternalSupplyReportRowDto
import com.pharmacy.backend.reporting.dto.InternalSupplyProductLineReportDto
import com.pharmacy.backend.reporting.dto.ProductProfitabilityReportRowDto
import com.pharmacy.backend.reporting.dto.PurchaserPurchaseReportRowDto
import com.pharmacy.backend.reporting.dto.SupplierPurchaseReportRowDto
import java.sql.ResultSet
import java.sql.Timestamp
import java.sql.Types
import java.time.LocalDate
import java.time.Instant
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class MonthlyReportRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) {
    fun purchaseBySupplier(
        tenantId: UUID,
        from: LocalDate,
        to: LocalDate,
        purchaserUserId: UUID?,
    ): List<SupplierPurchaseReportRowDto> = jdbc.query(
        """
        SELECT supplier.supplier_id,
               supplier.supplier_name,
               header.purchase_channel,
               SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.inventory_base_quantity_delta)::bigint AS quantity,
               SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.signed_purchase_amount) AS amount
        FROM purchase_transaction_header header
        JOIN purchase_transaction_detail detail
          ON detail.tenant_id = header.tenant_id
         AND detail.purchase_transaction_id = header.purchase_transaction_id
        JOIN supplier supplier
          ON supplier.tenant_id = header.tenant_id
         AND supplier.supplier_id = header.supplier_id
        WHERE header.tenant_id = :tenantId
          AND header.purchase_date >= :fromDate
          AND header.purchase_date < :toDate
          AND header.status IN ('posted', 'reversed')
          AND (CAST(:purchaserUserId AS uuid) IS NULL OR header.purchaser_user_id = CAST(:purchaserUserId AS uuid))
        GROUP BY supplier.supplier_id, supplier.supplier_name, header.purchase_channel
        HAVING SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.inventory_base_quantity_delta) <> 0
            OR SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.signed_purchase_amount) <> 0
        ORDER BY supplier.supplier_name, header.purchase_channel
        """.trimIndent(),
        parameters(tenantId, from, to, purchaserUserId),
    ) { row, _ ->
        SupplierPurchaseReportRowDto(
            supplierId = row.uuid("supplier_id"),
            supplierName = row.getString("supplier_name"),
            purchaseType = row.getString("purchase_channel"),
            quantity = row.getLong("quantity"),
            amount = row.getBigDecimal("amount"),
        )
    }

    fun purchaseByPurchaser(
        tenantId: UUID,
        from: LocalDate,
        to: LocalDate,
        purchaserUserId: UUID?,
    ): List<PurchaserPurchaseReportRowDto> = jdbc.query(
        """
        SELECT users.user_id,
               users.name,
               header.purchase_channel,
               SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.inventory_base_quantity_delta)::bigint AS quantity,
               SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.signed_purchase_amount) AS amount
        FROM purchase_transaction_header header
        JOIN purchase_transaction_detail detail
          ON detail.tenant_id = header.tenant_id
         AND detail.purchase_transaction_id = header.purchase_transaction_id
        JOIN application_user users
          ON users.tenant_id = header.tenant_id
         AND users.user_id = header.purchaser_user_id
        WHERE header.tenant_id = :tenantId
          AND header.purchase_date >= :fromDate
          AND header.purchase_date < :toDate
          AND header.status IN ('posted', 'reversed')
          AND (CAST(:purchaserUserId AS uuid) IS NULL OR header.purchaser_user_id = CAST(:purchaserUserId AS uuid))
        GROUP BY users.user_id, users.name, header.purchase_channel
        HAVING SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.inventory_base_quantity_delta) <> 0
            OR SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * detail.signed_purchase_amount) <> 0
        ORDER BY users.name, header.purchase_channel
        """.trimIndent(),
        parameters(tenantId, from, to, purchaserUserId),
    ) { row, _ ->
        PurchaserPurchaseReportRowDto(
            purchaserUserId = row.uuid("user_id"),
            purchaserName = row.getString("name"),
            purchaseType = row.getString("purchase_channel"),
            quantity = row.getLong("quantity"),
            amount = row.getBigDecimal("amount"),
        )
    }

    fun internalSupplyBySalesRep(
        tenantId: UUID,
        from: LocalDate,
        to: LocalDate,
        salesRepUserId: UUID?,
    ): List<InternalSupplyReportRowDto> {
        val lines = jdbc.query(
            """
            SELECT users.user_id,
                   users.name,
                   family.product_family_id,
                   family.family_name,
                   product.product_id,
                   product.product_name,
                   variant.product_variant_id,
                   variant.variant_name,
                   variant.variant_code,
                   SUM((CASE WHEN header.reversal_of_internal_supply_id IS NULL THEN 1 ELSE -1 END)
                       * detail.quantity)::bigint AS quantity,
                   SUM(detail.internal_supply_amount) AS amount
            FROM internal_supply_header header
            JOIN internal_supply_detail detail
              ON detail.tenant_id = header.tenant_id
             AND detail.internal_supply_id = header.internal_supply_id
            JOIN application_user users
              ON users.tenant_id = header.tenant_id
             AND users.user_id = header.sales_rep_user_id
            JOIN product_variant variant
              ON variant.tenant_id = detail.tenant_id
             AND variant.product_variant_id = detail.product_variant_id
            JOIN product product
              ON product.tenant_id = variant.tenant_id
             AND product.product_id = variant.product_id
            LEFT JOIN product_family family
              ON family.tenant_id = product.tenant_id
             AND family.product_family_id = product.product_family_id
            WHERE header.tenant_id = :tenantId
              AND header.supply_date >= :fromDate
              AND header.supply_date < :toDate
              AND header.status IN ('posted', 'reversed')
              AND (CAST(:purchaserUserId AS uuid) IS NULL OR users.user_id = CAST(:purchaserUserId AS uuid))
            GROUP BY users.user_id, users.name,
                     family.product_family_id, family.family_name,
                     product.product_id, product.product_name,
                     variant.product_variant_id, variant.variant_name, variant.variant_code
            HAVING SUM((CASE WHEN header.reversal_of_internal_supply_id IS NULL THEN 1 ELSE -1 END)
                       * detail.quantity) <> 0
                OR SUM(detail.internal_supply_amount) <> 0
            ORDER BY users.name,
                     COALESCE(family.family_name, product.product_name),
                     product.product_name, variant.variant_name, variant.product_variant_id
            """.trimIndent(),
            parameters(tenantId, from, to, salesRepUserId),
        ) { row, _ ->
            InternalSupplyProductLineProjection(
                salesRepUserId = row.uuid("user_id"),
                salesRepName = row.getString("name"),
                line = InternalSupplyProductLineReportDto(
                    productFamilyId = row.uuidOrNull("product_family_id"),
                    productFamilyName = row.getString("family_name"),
                    productId = row.uuid("product_id"),
                    productName = row.getString("product_name"),
                    productVariantId = row.uuid("product_variant_id"),
                    productVariantName = row.getString("variant_name"),
                    productVariantSku = row.getString("variant_code").orEmpty(),
                    quantity = row.getLong("quantity"),
                    amount = row.getBigDecimal("amount"),
                ),
            )
        }
        return lines.groupBy { it.salesRepUserId to it.salesRepName }.map { (actor, actorLines) ->
            val productLines = actorLines.map(InternalSupplyProductLineProjection::line)
            InternalSupplyReportRowDto(
                salesRepUserId = actor.first,
                salesRepName = actor.second,
                quantity = productLines.sumOf(InternalSupplyProductLineReportDto::quantity),
                amount = productLines.fold(java.math.BigDecimal.ZERO) { total, line -> total + line.amount },
                productLines = productLines,
            )
        }
    }

    fun productProfitability(
        tenantId: UUID,
        from: LocalDate,
        to: LocalDate,
        salesRepUserId: UUID?,
        fromInstant: Instant,
        toInstant: Instant,
    ): List<ProductProfitabilityReportRowDto> = jdbc.query(
        """
        WITH purchase AS (
            SELECT variant.product_id,
                   SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                       * detail.inventory_base_quantity_delta)::bigint AS quantity,
                   SUM((CASE WHEN header.reversal_of_purchase_transaction_id IS NULL THEN 1 ELSE -1 END)
                       * detail.signed_purchase_amount) AS amount
            FROM purchase_transaction_header header
            JOIN purchase_transaction_detail detail
              ON detail.tenant_id = header.tenant_id
             AND detail.purchase_transaction_id = header.purchase_transaction_id
            JOIN product_variant variant
              ON variant.tenant_id = detail.tenant_id
             AND variant.product_variant_id = detail.product_variant_id
            WHERE header.tenant_id = :tenantId
              AND header.purchase_date >= :fromDate
              AND header.purchase_date < :toDate
              AND header.status IN ('posted', 'reversed')
              AND (CAST(:purchaserUserId AS uuid) IS NULL OR header.purchaser_user_id = CAST(:purchaserUserId AS uuid))
            GROUP BY variant.product_id
        ), supply AS (
            SELECT variant.product_id,
                   SUM((CASE WHEN header.reversal_of_internal_supply_id IS NULL THEN 1 ELSE -1 END)
                       * detail.quantity)::bigint AS quantity,
                   SUM(detail.internal_supply_amount) AS amount
            FROM internal_supply_header header
            JOIN internal_supply_detail detail
              ON detail.tenant_id = header.tenant_id
             AND detail.internal_supply_id = header.internal_supply_id
            JOIN product_variant variant
              ON variant.tenant_id = detail.tenant_id
             AND variant.product_variant_id = detail.product_variant_id
            WHERE header.tenant_id = :tenantId
              AND header.supply_date >= :fromDate
              AND header.supply_date < :toDate
              AND header.status IN ('posted', 'reversed')
              AND (CAST(:purchaserUserId AS uuid) IS NULL OR header.sales_rep_user_id = CAST(:purchaserUserId AS uuid))
            GROUP BY variant.product_id
        ), sales AS (
            SELECT variant.product_id,
                   SUM((CASE WHEN header.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                       * CASE WHEN detail.line_action = 'return' THEN -detail.quantity ELSE detail.quantity END)::bigint AS quantity,
                   SUM((CASE WHEN header.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                       * detail.signed_line_amount) AS amount,
                   SUM((CASE WHEN header.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                       * detail.company_margin_amount) AS company_profit,
                   SUM((CASE WHEN header.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                       * detail.rep_margin_amount) AS sales_rep_profit
            FROM sales_transaction_header header
            JOIN sales_transaction_detail detail
              ON detail.tenant_id = header.tenant_id
             AND detail.sales_transaction_id = header.sales_transaction_id
            JOIN product_variant variant
              ON variant.tenant_id = detail.tenant_id
             AND variant.product_variant_id = detail.product_variant_id
            WHERE header.tenant_id = :tenantId
              AND header.sales_transaction_date >= :fromDate
              AND header.sales_transaction_date < :toDate
              AND header.status IN ('posted', 'reversed')
              AND header.sales_transaction_type IN ('sale', 'sale_return', 'return')
              AND (CAST(:purchaserUserId AS uuid) IS NULL OR header.owner_user_id = CAST(:purchaserUserId AS uuid))
            GROUP BY variant.product_id
        )
        SELECT product.product_id,
               product.product_name,
               COALESCE(purchase.quantity, 0) AS purchased_quantity,
               COALESCE(purchase.amount, 0) AS purchase_amount,
               COALESCE(supply.quantity, 0) AS supply_quantity,
               COALESCE(supply.amount, 0) AS supply_amount,
               COALESCE(sales.quantity, 0) AS sales_quantity,
               COALESCE(sales.amount, 0) AS sales_amount,
               COALESCE(sales.company_profit, 0) AS company_profit,
               COALESCE(sales.sales_rep_profit, 0) AS sales_rep_profit,
               COALESCE(sales.company_profit, 0) + COALESCE(sales.sales_rep_profit, 0)
                   AS total_profit
        FROM product product
        LEFT JOIN purchase ON purchase.product_id = product.product_id
        LEFT JOIN supply ON supply.product_id = product.product_id
        LEFT JOIN sales ON sales.product_id = product.product_id
        WHERE product.tenant_id = :tenantId
          AND (purchase.product_id IS NOT NULL OR supply.product_id IS NOT NULL OR sales.product_id IS NOT NULL)
        ORDER BY product.product_name
        """.trimIndent(),
        parameters(tenantId, from, to, salesRepUserId).apply {
            addValue("fromInstant", Timestamp.from(fromInstant), Types.TIMESTAMP)
            addValue("toInstant", Timestamp.from(toInstant), Types.TIMESTAMP)
        },
    ) { row, _ ->
        ProductProfitabilityReportRowDto(
            productId = row.uuid("product_id"),
            productName = row.getString("product_name"),
            purchasedQuantity = row.getLong("purchased_quantity"),
            purchaseAmount = row.getBigDecimal("purchase_amount"),
            internalSupplyQuantity = row.getLong("supply_quantity"),
            internalSupplyAmount = row.getBigDecimal("supply_amount"),
            salesQuantity = row.getLong("sales_quantity"),
            salesAmount = row.getBigDecimal("sales_amount"),
            companyProfit = row.getBigDecimal("company_profit"),
            salesRepProfit = row.getBigDecimal("sales_rep_profit"),
            totalProfit = row.getBigDecimal("total_profit"),
        )
    }

    private fun parameters(
        tenantId: UUID,
        from: LocalDate,
        to: LocalDate,
        purchaserUserId: UUID?,
    ) = MapSqlParameterSource()
        .addValue("tenantId", tenantId)
        .addValue("fromDate", from)
        .addValue("toDate", to)
        .addValue("purchaserUserId", purchaserUserId)

    private fun ResultSet.uuid(column: String): UUID = getObject(column, UUID::class.java)

    private fun ResultSet.uuidOrNull(column: String): UUID? = getObject(column, UUID::class.java)

    private data class InternalSupplyProductLineProjection(
        val salesRepUserId: UUID,
        val salesRepName: String,
        val line: InternalSupplyProductLineReportDto,
    )
}
