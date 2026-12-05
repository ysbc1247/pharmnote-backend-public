package com.pharmacy.backend.common.money

import java.math.BigDecimal
import java.math.RoundingMode

/** Approved ten-percent VAT-inclusive whole-won allocation for new documents. */
object InclusiveWonTax {
    data class Split(val supply: BigDecimal, val vat: BigDecimal)

    fun split(gross: BigDecimal): Split {
        val wholeGross = gross.setScale(0, RoundingMode.UNNECESSARY)
        val supply = wholeGross.divide(BigDecimal("1.1"), 0, RoundingMode.HALF_UP)
        return Split(supply, wholeGross.subtract(supply))
    }

    /** Cumulative rounding carries residual won in original line order, including returns. */
    fun allocate(grossAmounts: List<BigDecimal>, supplyTotal: BigDecimal = split(
        grossAmounts.fold(BigDecimal.ZERO, BigDecimal::add),
    ).supply): List<Split> {
        var cumulativeGross = BigDecimal.ZERO
        var cumulativeSupply = BigDecimal.ZERO
        val result = grossAmounts.map { gross ->
            cumulativeGross = cumulativeGross.add(gross)
            val nextSupply = split(cumulativeGross).supply
            val lineSupply = nextSupply.subtract(cumulativeSupply)
            cumulativeSupply = nextSupply
            Split(lineSupply, gross.subtract(lineSupply))
        }.toMutableList()
        // A persisted source invoice may have an explicitly approved split. Keep it authoritative.
        val residual = supplyTotal.subtract(cumulativeSupply)
        if (residual.signum() != 0) {
            val index = grossAmounts.indexOfLast { it.signum() != 0 }.takeIf { it >= 0 }
                ?: throw IllegalArgumentException("A nonzero invoice allocation needs a chargeable line")
            val previous = result[index]
            result[index] = Split(previous.supply.add(residual), previous.vat.subtract(residual))
        }
        return result
    }
}
