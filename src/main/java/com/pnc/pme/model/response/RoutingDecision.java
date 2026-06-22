package com.pnc.pme.model.response;

import com.pnc.pme.constant.Constants;

import java.util.List;

/**
 * The engine's raw result: the chosen route (null if none) plus the evaluation trail.
 * The service turns this into the API response and decides the statusCode.
 */
public record RoutingDecision(
        String selectedRoute,
        String reason,
        List<RouteTrailEntry> evaluationTrail) {

    public static RoutingDecision routed(String routeId, List<RouteTrailEntry> trail) {
        return new RoutingDecision(routeId, Constants.REASON_ROUTED_PREFIX + routeId, trail);
    }

    public static RoutingDecision noRoute(List<RouteTrailEntry> trail) {
        return new RoutingDecision(null, Constants.REASON_NO_ROUTE, trail);
    }
}
