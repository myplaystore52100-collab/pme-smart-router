package com.pnc.pme.model.enums;

import org.springframework.http.HttpStatus;

/**
 * The SRP error codes the API returns, each with its HTTP status and default description.
 * SRP-0001/0002 came from the BSA story; the rest cover our other validation and lookup
 * cases. Keeping them in one place means the controller, handler and docs stay in sync.
 */
public enum ReasonCode {

    MISSING_MESSAGE_ID("SRP-0001", "Missing Message Id", HttpStatus.BAD_REQUEST),
    MISSING_CUSTOMER_ID("SRP-0002", "Missing Customer Id", HttpStatus.BAD_REQUEST),
    INVALID_REQUEST_FIELD("SRP-0003", "Invalid request field", HttpStatus.BAD_REQUEST),
    CUSTOMER_NOT_FOUND("SRP-0004", "Customer not found", HttpStatus.NOT_FOUND),
    CUSTOMER_INACTIVE("SRP-0005", "Customer is inactive", HttpStatus.UNPROCESSABLE_ENTITY),
    NO_ROUTING_SEQUENCE("SRP-0006", "No routing configuration for customer", HttpStatus.BAD_REQUEST),
    SERVICE_NOT_READY("SRP-0007", "Service not ready", HttpStatus.SERVICE_UNAVAILABLE),
    MISSING_TRACE_ID("SRP-0008", "Missing Trace Id", HttpStatus.BAD_REQUEST),
    MISSING_PAYMENT_TYPE("SRP-0009", "Missing Payment Type", HttpStatus.BAD_REQUEST),
    UNSUPPORTED_PAYMENT_TYPE("SRP-0010", "Unsupported payment type", HttpStatus.BAD_REQUEST),
    INTERNAL_ERROR("SRP-0099", "Internal error", HttpStatus.INTERNAL_SERVER_ERROR);

    private final String code;
    private final String description;
    private final HttpStatus httpStatus;

    ReasonCode(String code, String description, HttpStatus httpStatus) {
        this.code = code;
        this.description = description;
        this.httpStatus = httpStatus;
    }

    public String code() {
        return code;
    }

    public String description() {
        return description;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}
