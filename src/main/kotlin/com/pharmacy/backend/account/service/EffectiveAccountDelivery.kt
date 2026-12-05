package com.pharmacy.backend.account.service

import com.pharmacy.backend.account.entity.AccountEntity
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode

data class EffectiveAccountDelivery(
    val recipientName: String?, val phone: String?, val addressLine1: String?,
    val addressLine2: String?, val postalCode: String?,
) {
    fun requireComplete(): EffectiveAccountDelivery {
        val missing = listOfNotNull(
            "수령인".takeIf { recipientName == null }, "연락처".takeIf { phone == null },
            "배송주소".takeIf { addressLine1 == null },
        )
        if (missing.isNotEmpty()) throw BusinessException(
            ErrorCode.INVALID_TRANSACTION_STATE,
            publicMessage = "${missing.joinToString("·")} 정보가 없습니다. 거래처 상세에서 배송정보를 확인하고 웹 거래처 관리에서 수정해 주세요.",
        )
        return this
    }

    companion object {
        private fun normalized(value: String?) = value?.trim()?.takeIf(String::isNotBlank)
        fun resolve(account: AccountEntity) = EffectiveAccountDelivery(
            recipientName = normalized(if (account.usePrimaryContactForDelivery) account.primaryContactName else account.deliveryRecipientName),
            phone = if (account.usePrimaryContactForDelivery) normalized(account.mobilePhone) ?: normalized(account.phone) else normalized(account.deliveryPhone),
            addressLine1 = normalized(if (account.usePrimaryAddressForDelivery) account.addressLine1 else account.deliveryAddressLine1),
            addressLine2 = normalized(if (account.usePrimaryAddressForDelivery) account.addressLine2 else account.deliveryAddressLine2),
            postalCode = normalized(if (account.usePrimaryAddressForDelivery) account.postalCode else account.deliveryPostalCode),
        )
    }
}
