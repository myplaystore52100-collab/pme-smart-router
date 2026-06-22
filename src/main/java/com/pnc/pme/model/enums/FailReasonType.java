package com.pnc.pme.model.enums;

/**
 * Categorises why a route failed, surfaced in the evaluation trail so
 * callers and operations can distinguish the cause without parsing text.
 */
public enum FailReasonType {
    ABA_NOT_ELIGIBLE,
    ABA_MAX_LIMIT,
    CONDITION_FAILED,
    SKIPPED
}
