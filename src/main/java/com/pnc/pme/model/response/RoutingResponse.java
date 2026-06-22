package com.pnc.pme.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * The response envelope for /route. Same shape whether we routed, found no route, or
 * failed validation, so the caller always reads statusCode first and goes from there.
 *
 *  - SUCCESS : selectedRoute + reason + trail populated
 *  - NO_ROUTE: selectedRoute null, trail shows why each route failed (still HTTP 200)
 *  - FAIL    : reasonCode + statusDesc populated (validation/lookup errors)
 *
 * Null fields are dropped from the JSON so a success response doesn't carry empty error
 * fields and vice versa.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RoutingResponse(
        String traceId,
        OffsetDateTime timestamp,
        String msgId,
        String customerId,
        String statusCode,
        String selectedRoute,
        String reason,
        List<RouteTrailEntry> evaluationTrail,
        String reasonCode,
        String statusDesc) {
}
