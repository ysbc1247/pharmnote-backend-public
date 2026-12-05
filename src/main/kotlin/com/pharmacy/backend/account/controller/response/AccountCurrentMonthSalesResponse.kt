package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.AccountCurrentMonthSalesDto
import java.math.BigDecimal
import java.time.YearMonth

data class AccountCurrentMonthSalesResponse(
    val month: YearMonth,
    val netSalesAmount: BigDecimal,
) {
    companion object {
        fun from(dto: AccountCurrentMonthSalesDto) = AccountCurrentMonthSalesResponse(
            month = dto.month,
            netSalesAmount = dto.netSalesAmount,
        )
    }
}
