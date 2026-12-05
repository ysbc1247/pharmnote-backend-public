package com.pharmacy.backend.audit.dto

enum class SecurityAuditAction(
    val code: String,
) {
    LOGIN_FAILED("auth.login.failed"),
    LOGIN_SUCCEEDED("auth.login.succeeded"),
    LOGIN_BLOCKED("auth.login.blocked"),
    PROTOTYPE_ADMIN_LOGIN_SUCCEEDED("auth.prototype_admin_login.succeeded"),
    PROTOTYPE_ADMIN_LOGIN_BLOCKED("auth.prototype_admin_login.blocked"),
    REFRESH_REUSE_DETECTED("auth.refresh.reuse_detected"),
    TOKEN_REFRESHED("auth.token.refreshed"),
    LOGOUT("auth.logout"),
    AUTHENTICATION_FAILED("auth.authentication.failed"),
    ACCESS_DENIED("auth.access.denied"),
}
