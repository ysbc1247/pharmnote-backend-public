package com.pharmacy.backend.common.web

object CorrelationIdHolder {
    private val current = ThreadLocal<String>()

    fun set(correlationId: String) {
        current.set(correlationId)
    }

    fun getRequired(): String = current.get() ?: "unavailable"

    fun clear() {
        current.remove()
    }
}
