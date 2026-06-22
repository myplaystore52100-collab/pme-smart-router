package com.pnc.pme.exception;

/**
 * See message for meaning.
 */
public class CustomerNotFoundException extends RuntimeException {
    public CustomerNotFoundException(String message) {
        super(message);
    }
}
