package com.pharmacy.backend.common.security

import com.pharmacy.backend.auth.token.JwtAccessTokenService
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.tenant.context.TenantContextHolder
import java.util.UUID
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component

@Component
class JwtActorResolver {

    fun resolve(authentication: JwtAuthenticationToken): ActorDto {
        val tenant = TenantContextHolder.getRequired()
        val userId = runCatching {
            UUID.fromString(authentication.token.subject)
        }.getOrElse {
            throw BusinessException(ErrorCode.INVALID_ACCESS_TOKEN, it)
        }
        val role = authentication.token.getClaimAsString(JwtAccessTokenService.CLAIM_ROLE)
            ?: throw BusinessException(ErrorCode.INVALID_ACCESS_TOKEN)
        val roles = authentication.token
            .getClaimAsStringList(JwtAccessTokenService.CLAIM_ROLES)
            ?.toSet()
            ?.takeIf(Set<String>::isNotEmpty)
            ?: setOf(role)
        return ActorDto(
            tenantId = tenant.tenantId,
            userId = userId,
            role = role,
            roles = roles,
        )
    }
}
