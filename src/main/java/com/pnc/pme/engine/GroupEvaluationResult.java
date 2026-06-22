package com.pnc.pme.engine;

import com.pnc.pme.model.enums.FailReasonType;

/**
 * Result of evaluating all condition groups of a route.
 */
public record GroupEvaluationResult(boolean passed, FailReasonType failReasonType, String reason) {

    public static GroupEvaluationResult pass() {
        return new GroupEvaluationResult(true, null, null);
    }

    public static GroupEvaluationResult fail(FailReasonType type, String reason) {
        return new GroupEvaluationResult(false, type, reason);
    }
}
