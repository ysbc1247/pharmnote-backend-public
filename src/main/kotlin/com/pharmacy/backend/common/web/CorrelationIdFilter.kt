package com.pharmacy.backend.common.web

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.util.UUID
import org.slf4j.MDC
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelationIdFilter : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val correlationId = request.getHeader(CORRELATION_HEADER)
            ?.takeIf(CORRELATION_PATTERN::matches)
            ?: UUID.randomUUID().toString()
        CorrelationIdHolder.set(correlationId)
        MDC.put(MDC_KEY, correlationId)
        response.setHeader(CORRELATION_HEADER, correlationId)

        try {
            filterChain.doFilter(request, response)
        } finally {
            MDC.remove(MDC_KEY)
            CorrelationIdHolder.clear()
        }
    }

    private companion object {
        const val CORRELATION_HEADER = "X-Correlation-Id"
        const val MDC_KEY = "correlationId"
        val CORRELATION_PATTERN = Regex("[A-Za-z0-9_-]{8,100}")
    }
}
