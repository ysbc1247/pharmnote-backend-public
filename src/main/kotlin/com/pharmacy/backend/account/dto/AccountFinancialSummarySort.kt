package com.pharmacy.backend.account.dto

enum class AccountFinancialSummarySort(val code: String) {
    ACCOUNT_NAME_ASC("account_name_asc"),
    NET_SALES_DESC("net_sales_desc"),
    COLLECTION_DESC("collection_desc"),
    CURRENT_RECEIVABLE_DESC("current_receivable_desc"),
    INITIAL_RECEIVABLE_UNREGISTERED("initial_receivable_unregistered"),
    ;

    companion object {
        fun fromCode(value: String?): AccountFinancialSummarySort? =
            entries.firstOrNull { it.code == value }
    }
}
