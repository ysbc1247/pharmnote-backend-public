package com.pharmacy.backend.common.security

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class AuthorizationService {

    fun requireAnyRole(actor: ActorDto, vararg roles: String) {
        if (actor.roles.none(roles.toSet()::contains)) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
    }

    fun requireOwnerOrAdmin(actor: ActorDto, ownerUserId: UUID) {
        if (ADMIN_ROLE !in actor.roles && actor.userId != ownerUserId) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
    }

    companion object {
        const val ADMIN_ROLE = "admin"
        const val SALES_REP_ROLE = "sales_rep"
        const val SUPPLIER_ROLE = "supplier"
    }
}
