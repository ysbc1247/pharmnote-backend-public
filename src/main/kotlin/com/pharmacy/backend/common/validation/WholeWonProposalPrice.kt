package com.pharmacy.backend.common.validation

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import java.math.BigDecimal
import kotlin.reflect.KClass

@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [WholeWonProposalPriceValidator::class])
annotation class WholeWonProposalPrice(
    val message: String = "{validation.price.wholeWonProposal}",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)

class WholeWonProposalPriceValidator : ConstraintValidator<WholeWonProposalPrice, BigDecimal> {
    override fun isValid(value: BigDecimal?, context: ConstraintValidatorContext): Boolean =
        isWholeWonProposalPrice(value)
}

/** PPR/APM proposal columns are NUMERIC(18,0); actual transaction prices are separate. */
fun requireWholeWonProposalPrice(value: BigDecimal?) {
    if (!isWholeWonProposalPrice(value)) throw BusinessException(ErrorCode.VALIDATION_FAILED)
}

private fun isWholeWonProposalPrice(value: BigDecimal?): Boolean = value == null ||
    (value.signum() >= 0 && value <= MAX_PROPOSAL_PRICE && value.stripTrailingZeros().scale() <= 0)

private val MAX_PROPOSAL_PRICE = BigDecimal("999999999999999999")
