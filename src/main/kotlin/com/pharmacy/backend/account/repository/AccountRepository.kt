package com.pharmacy.backend.account.repository

import com.pharmacy.backend.account.entity.AccountEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface AccountRepository : JpaRepository<AccountEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): AccountEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT account
        FROM AccountEntity account
        WHERE account.tenantId = :tenantId
          AND account.id = :id
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("id") id: UUID,
    ): AccountEntity?

    fun findAllByTenantId(tenantId: UUID, pageable: Pageable): Page<AccountEntity>

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<AccountEntity>

    fun findAllByTenantIdAndOwnerUserId(
        tenantId: UUID,
        ownerUserId: UUID,
        pageable: Pageable,
    ): Page<AccountEntity>

    @Query(
        value = """
        SELECT COALESCE(
            MAX(CAST(SUBSTRING(account_code FROM '^ACC-([0-9]+)$') AS INTEGER)),
            0
        )
        FROM account
        WHERE tenant_id = :tenantId
          AND account_code ~ '^ACC-[0-9]+$'
        """,
        nativeQuery = true,
    )
    fun findMaxGeneratedCodeNumber(@Param("tenantId") tenantId: UUID): Int

    @Query(
        """
        SELECT account
        FROM AccountEntity account
        WHERE account.tenantId = :tenantId
          AND (
            LOWER(account.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(account.code) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.businessRegistrationNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.pharmacyLicenseNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.licenseNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun searchAll(
        @Param("tenantId") tenantId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<AccountEntity>

    @Query(
        """
        SELECT account
        FROM AccountEntity account
        WHERE account.tenantId = :tenantId
          AND account.ownerUserId = :ownerUserId
          AND (
            LOWER(account.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(account.code) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.businessRegistrationNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.pharmacyLicenseNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.licenseNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(account.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun searchByOwner(
        @Param("tenantId") tenantId: UUID,
        @Param("ownerUserId") ownerUserId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<AccountEntity>
}
