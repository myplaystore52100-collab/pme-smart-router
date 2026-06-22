package com.pnc.pme.engine.operator;

import com.pnc.pme.exception.ConditionEvaluationException;

import java.math.BigDecimal;

/**
 * Small helper the numeric operators share for turning a field value into a BigDecimal.
 * Money never goes through double/float.
 */
final class OperatorSupport {

    private OperatorSupport() {
    }

    static BigDecimal toBigDecimal(Object value, String fieldName) {
        if (value == null) {
            throw new ConditionEvaluationException("Cannot convert null to number for field " + fieldName);
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException ex) {
            throw new ConditionEvaluationException(
                    "Value '" + value + "' for field " + fieldName + " is not numeric");
        }
    }
}
