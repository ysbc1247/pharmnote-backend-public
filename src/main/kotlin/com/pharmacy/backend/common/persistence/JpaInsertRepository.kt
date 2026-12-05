package com.pharmacy.backend.common.persistence

import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository

@Repository
class JpaInsertRepository(
    private val entityManager: EntityManager,
) {
    fun <T : Any> insert(entity: T): T {
        entityManager.persist(entity)
        return entity
    }

    fun <T : Any> insertAll(entities: Iterable<T>): List<T> =
        entities.map(::insert)

    fun <T : Any> insertAllAndFlush(entities: Iterable<T>): List<T> {
        val inserted = insertAll(entities)
        entityManager.flush()
        return inserted
    }

    fun <T : Any> insertAndFlush(entity: T): T {
        insert(entity)
        entityManager.flush()
        return entity
    }
}
