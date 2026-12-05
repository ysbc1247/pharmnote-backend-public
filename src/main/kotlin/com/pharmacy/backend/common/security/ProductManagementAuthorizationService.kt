package com.pharmacy.backend.common.security

import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.auth.repository.AppUserRoleRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Resolve the current grant on every request; tokens never confer this capability. */
@Service
class ProductManagementAuthorizationService(
    private val users: AppUserRepository,
    private val roles: AppUserRoleRepository,
) {
    @Transactional(readOnly = true)
    fun canManage(actor: ActorDto): Boolean {
        val user = users.findByTenantIdAndId(actor.tenantId, actor.userId) ?: return false
        if (user.status != "active") return false
        val currentRoles = roles.findAllByIdTenantIdAndIdUserId(actor.tenantId, actor.userId)
            .mapTo(mutableSetOf()) { it.id.roleCode }.ifEmpty { setOf(user.role) }
        return AuthorizationService.ADMIN_ROLE in currentRoles ||
            (AuthorizationService.SALES_REP_ROLE in currentRoles && user.productManagementEnabled)
    }

    /** Destructive commands re-evaluate this scalar after waiting; JPA user entities may be cached. */
    fun requireManageFresh(actor: ActorDto) {
        if (!users.hasCurrentProductManagementGrant(actor.tenantId,actor.userId)) throw BusinessException(ErrorCode.ACCESS_DENIED)
    }

    fun requireManage(actor: ActorDto) {
        if (!canManage(actor)) throw BusinessException(ErrorCode.ACCESS_DENIED)
    }
}
