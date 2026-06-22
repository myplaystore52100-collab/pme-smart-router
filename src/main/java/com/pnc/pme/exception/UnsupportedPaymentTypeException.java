package com.pnc.pme.exception;

/**
 * Thrown on the payment-type routing path when the incoming paymentType has no entry in the
 * payment-type-routes config, so there are no rails to try. Surfaces as SRP-0010 (FAIL).
 */
public class UnsupportedPaymentTypeException extends RuntimeException {
    public UnsupportedPaymentTypeException(String message) {
        super(message);
    }
}
