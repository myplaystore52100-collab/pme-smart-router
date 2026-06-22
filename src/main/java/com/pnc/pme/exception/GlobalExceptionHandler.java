package com.pnc.pme.exception;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.model.enums.ReasonCode;
import com.pnc.pme.model.response.RoutingResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.OffsetDateTime;

/**
 * Turns exceptions into the same response envelope the happy path uses, with statusCode
 * FAIL plus an SRP reasonCode and description. The caller parses every response the same
 * way regardless of outcome.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RoutingResponse> handleBodyValidation(MethodArgumentNotValidException ex) {
        // Map the first field error to an SRP code. Missing msgId/customerId get their own
        // codes; anything else is a generic invalid-field.
        String field = ex.getBindingResult().getFieldErrors().isEmpty() ? null
                : ex.getBindingResult().getFieldErrors().get(0).getField();
        ReasonCode reason = switch (field == null ? "" : field) {
            case "msgId" -> ReasonCode.MISSING_MESSAGE_ID;
            case "customerId" -> ReasonCode.MISSING_CUSTOMER_ID;
            case "paymentType" -> ReasonCode.MISSING_PAYMENT_TYPE;
            default -> ReasonCode.INVALID_REQUEST_FIELD;
        };
        return build(reason);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<RoutingResponse> handleMissingHeader(MissingRequestHeaderException ex) {
        // The only required header is X-Trace-Id; anything else missing is still a bad request.
        if (Constants.TRACE_ID_HEADER.equalsIgnoreCase(ex.getHeaderName())) {
            return build(ReasonCode.MISSING_TRACE_ID);
        }
        return build(ReasonCode.INVALID_REQUEST_FIELD);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<RoutingResponse> handleConstraint(ConstraintViolationException ex) {
        return build(ReasonCode.INVALID_REQUEST_FIELD);
    }

    @ExceptionHandler(ServiceNotReadyException.class)
    public ResponseEntity<RoutingResponse> handleServiceNotReady(ServiceNotReadyException ex) {
        return build(ReasonCode.SERVICE_NOT_READY);
    }

    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<RoutingResponse> handleCustomerNotFound(CustomerNotFoundException ex) {
        return build(ReasonCode.CUSTOMER_NOT_FOUND);
    }

    @ExceptionHandler(CustomerInactiveException.class)
    public ResponseEntity<RoutingResponse> handleCustomerInactive(CustomerInactiveException ex) {
        return build(ReasonCode.CUSTOMER_INACTIVE);
    }

    @ExceptionHandler(NoRoutingSequenceException.class)
    public ResponseEntity<RoutingResponse> handleNoRoutingSequence(NoRoutingSequenceException ex) {
        return build(ReasonCode.NO_ROUTING_SEQUENCE);
    }

    @ExceptionHandler(RefreshLockException.class)
    public ResponseEntity<RoutingResponse> handleRefreshLock(RefreshLockException ex) {
        // Refresh endpoints, not /route, but keep the same envelope.
        return build(ReasonCode.SERVICE_NOT_READY);
    }

    @ExceptionHandler(UnsupportedPaymentTypeException.class)
    public ResponseEntity<RoutingResponse> handleUnsupportedPaymentType(UnsupportedPaymentTypeException ex) {
        return build(ReasonCode.UNSUPPORTED_PAYMENT_TYPE);
    }

    @ExceptionHandler({UnsupportedOperatorException.class, UnknownFieldException.class,
            ConditionEvaluationException.class})
    public ResponseEntity<RoutingResponse> handleEngine(RuntimeException ex) {
        log.error("Engine error", ex);
        return build(ReasonCode.INTERNAL_ERROR);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RoutingResponse> handleFallback(Exception ex) {
        log.error("Unhandled error", ex);
        return build(ReasonCode.INTERNAL_ERROR);
    }

    private ResponseEntity<RoutingResponse> build(ReasonCode reason) {
        RoutingResponse body = new RoutingResponse(
                MDC.get(Constants.TRACE_ID_MDC_KEY),
                OffsetDateTime.now(),
                null,
                null,
                Constants.STATUS_FAIL,
                null,
                null,
                null,
                reason.code(),
                reason.description());
        return ResponseEntity.status(reason.httpStatus()).body(body);
    }
}
