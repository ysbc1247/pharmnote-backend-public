package com.pharmacy.backend.payment.repository

/** The report and its drill-down must use the same persisted collector, dates and channel. */
object PaymentReportScope {
    const val CHANNEL_SQL = """CASE
        WHEN sale.sales_channel = 'visit' THEN 'visit_sale'
        WHEN sale.sales_channel IN ('courier', 'vehicle_courier') THEN 'courier_sale'
        WHEN sale.sales_channel = 'manual' THEN 'manual_sale'
        ELSE 'other_sale' END"""
    const val PREDICATE = """
        payment.tenant_id = :tenantId
        AND payment.paid_at >= :fromInstant AND payment.paid_at < :toInstant
        AND payment.status IN ('posted', 'reversed')
        AND (:channel = 'all'
            OR (:channel = 'visit_sale' AND sale.sales_transaction_id IS NULL)
            OR :channel = ($CHANNEL_SQL))
        AND (CAST(:salesRepUserId AS uuid) IS NULL
            OR payment.collected_by_user_id = CAST(:salesRepUserId AS uuid))
    """
}
