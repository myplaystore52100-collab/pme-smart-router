package com.pnc.pme.model.response;

import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.RouteStatus;

/**
 * One entry in the evaluation trail: which route was tried, its position in the
 * customer sequence, whether it was eligible, and (if not) why.
 */
public record RouteTrailEntry(
        String route,
        int sequence,
        boolean eligible,
        RouteStatus status,
        FailReasonType failReasonType,
        String failedCondition) {
}
