package com.pharmacy.backend.common.text

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** Stored amounts are whole won; source unit prices retain up to four decimals. */
fun koreanWon(value: BigDecimal, unitPrice: Boolean = false): String =
    NumberFormat.getNumberInstance(Locale.KOREA).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = if (unitPrice) 4 else 0
        roundingMode = RoundingMode.HALF_UP
    }.format(value) + "원"
