package com.pharmacy.backend.common.error

import com.pharmacy.backend.common.web.CorrelationIdHolder
import jakarta.servlet.http.HttpServletResponse
import java.time.Clock
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class ApiErrorWriter(
    private val objectMapper: ObjectMapper,
    private val clock: Clock,
) {

    fun write(
        response: HttpServletResponse,
        errorCode: ErrorCode,
        fieldErrors: List<FieldErrorResponse> = emptyList(),
    ) {
        response.status = errorCode.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        objectMapper.writeValue(
            response.outputStream,
            ApiErrorResponse(
                code = errorCode.code,
                message = errorCode.message,
                detail = null,
                fieldErrors = fieldErrors,
                correlationId = CorrelationIdHolder.getRequired(),
                retryable = errorCode.retryable,
                occurredAt = clock.instant(),
            ),
        )
    }
}
