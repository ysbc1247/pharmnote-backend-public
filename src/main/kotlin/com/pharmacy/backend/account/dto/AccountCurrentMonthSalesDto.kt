package com.pharmacy.backend.account.dto

import java.math.BigDecimal
import java.time.YearMonth

data class AccountCurrentMonthSalesDto(
    val month: YearMonth,
    val netSalesAmount: BigDecimal,
)
