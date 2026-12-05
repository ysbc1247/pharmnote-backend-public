package com.pharmacy.backend.common.error

import com.pharmacy.backend.common.web.CorrelationIdHolder
import jakarta.validation.ConstraintViolationException
import java.time.Clock
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authorization.AuthorizationDeniedException
import org.springframework.validation.FieldError
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.ServletRequestBindingException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.servlet.resource.NoResourceFoundException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice
class GlobalExceptionHandler(
    private val clock: Clock,
) {

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(exception: BusinessException): ResponseEntity<ApiErrorResponse> =
        response(exception.errorCode, publicMessage = exception.publicMessage)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationException(
        exception: MethodArgumentNotValidException,
    ): ResponseEntity<ApiErrorResponse> {
        val fieldErrors = exception.bindingResult.allErrors.map { error ->
            FieldErrorResponse(
                field = (error as? FieldError)?.field ?: error.objectName,
                message = error.defaultMessage ?: ErrorCode.VALIDATION_FAILED.message,
            )
        }
        return response(ErrorCode.VALIDATION_FAILED, fieldErrors)
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(
        exception: ConstraintViolationException,
    ): ResponseEntity<ApiErrorResponse> {
        val fieldErrors = exception.constraintViolations.map { violation ->
            FieldErrorResponse(
                field = violation.propertyPath.toString(),
                message = violation.message,
            )
        }
        return response(ErrorCode.VALIDATION_FAILED, fieldErrors)
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleMethodValidation(
        exception: HandlerMethodValidationException,
    ): ResponseEntity<ApiErrorResponse> = response(ErrorCode.VALIDATION_FAILED)

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleMissingResource(
        exception: NoResourceFoundException,
    ): ResponseEntity<ApiErrorResponse> = response(ErrorCode.RESOURCE_NOT_FOUND)

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleUnsupportedMethod(
        exception: HttpRequestMethodNotSupportedException,
    ): ResponseEntity<ApiErrorResponse> = response(ErrorCode.UNSUPPORTED_METHOD, headers = exception.headers)

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleMalformedRequest(
        exception: HttpMessageNotReadableException,
    ): ResponseEntity<ApiErrorResponse> = response(ErrorCode.MALFORMED_REQUEST)

    @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
    fun handleUnsupportedMediaType(
        exception: HttpMediaTypeNotSupportedException,
    ): ResponseEntity<ApiErrorResponse> = response(ErrorCode.UNSUPPORTED_MEDIA_TYPE)

    @ExceptionHandler(
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class,
        ServletRequestBindingException::class,
    )
    fun handleInvalidRequestParameter(
        exception: Exception,
    ): ResponseEntity<ApiErrorResponse> = response(ErrorCode.MALFORMED_REQUEST)

    @ExceptionHandler(
        DataIntegrityViolationException::class,
        ObjectOptimisticLockingFailureException::class,
        org.springframework.dao.PessimisticLockingFailureException::class,
        jakarta.persistence.PessimisticLockException::class,
        jakarta.persistence.LockTimeoutException::class,
    )
    fun handleConflict(exception: Exception): ResponseEntity<ApiErrorResponse> =
        response(ErrorCode.CONFLICT)

    @ExceptionHandler(
        AccessDeniedException::class,
        AuthorizationDeniedException::class,
    )
    fun handleAccessDenied(exception: RuntimeException): ResponseEntity<ApiErrorResponse> =
        response(ErrorCode.ACCESS_DENIED)

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(exception: Exception): ResponseEntity<ApiErrorResponse> {
        logger.error(
            "Unhandled request failure correlationId={}",
            CorrelationIdHolder.getRequired(),
            exception,
        )
        return response(ErrorCode.INTERNAL_ERROR)
    }

    private fun response(
        errorCode: ErrorCode,
        fieldErrors: List<FieldErrorResponse> = emptyList(),
        headers: HttpHeaders = HttpHeaders.EMPTY,
        publicMessage: String? = null,
    ): ResponseEntity<ApiErrorResponse> = ResponseEntity
        .status(errorCode.status)
        .headers(headers)
        .body(
            ApiErrorResponse(
                code = errorCode.code,
                message = publicMessage ?: errorCode.message,
                detail = null,
                fieldErrors = fieldErrors,
                correlationId = CorrelationIdHolder.getRequired(),
                retryable = errorCode.retryable,
                occurredAt = clock.instant(),
            ),
        )

    private companion object {
        val logger = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)
    }
}
