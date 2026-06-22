package com.pnc.pme.engine;

import com.pnc.pme.model.enums.FailReasonType;

/**
 * Result of evaluating a single condition: passed plus, if failed, a reason and type.
 */
public record EvaluationResult(boolean passed, FailReasonType failReasonType, String reason) {

    public static EvaluationResult pass() {
        return new EvaluationResult(true, null, null);
    }

    public static EvaluationResult fail(FailReasonType type, String reason) {
        return new EvaluationResult(false, type, reason);
    }
}
