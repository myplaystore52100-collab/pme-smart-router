package com.pnc.pme.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

/**
 * The JSON body Router V2 posts to /smart-router/v1/route. The trace id is NOT here -
 * it travels in the X-Trace-Id header. These are the payment fields, pulled by the caller
 * from the PDS message.
 *
 * The patterns are a first line of defence against junk, oversized values and injection.
 */
public record RoutingRequest(

        @NotBlank(message = "Missing Message Id")
        @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$", message = "Invalid request field")
        String msgId,

        @NotBlank(message = "Missing Customer Id")
        @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$", message = "Invalid request field")
        String customerId,

        @Pattern(regexp = "^[A-Za-z0-9]{0,16}$", message = "Invalid request field")
        String cd,

        @Pattern(regexp = "^[0-9]{0,34}$", message = "Invalid request field")
        String aba,

        @Pattern(regexp = "^[0-9-]{0,10}$", message = "Invalid request field")
        String txnDate,

        BigDecimal txnAmt,

        @Pattern(regexp = "^[A-Za-z]{0,3}$", message = "Invalid request field")
        String txnCcy,

        @NotBlank(message = "Missing Payment Type")
        @Pattern(regexp = "^[A-Za-z0-9 _-]{1,40}$", message = "Invalid request field")
        String paymentType) {
}
