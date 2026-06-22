package com.pnc.pme.service;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.engine.RouteEligibilityEngine;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.request.RoutingRequest;
import com.pnc.pme.model.response.RoutingDecision;
import com.pnc.pme.model.response.RoutingResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;

/**
 * Ties a request together: build the context (which has already chosen the ordered list of
 * rails), run it through the engine, wrap the result in the response envelope.
 *
 * One engine, two ways the rail list was chosen (in the context builder):
 *   - intelligent routing ON  -> the customer's routing sequence
 *   - intelligent routing OFF -> the rails mapped to the incoming payment type
 * Either way the engine walks the list and the first eligible rail wins.
 *
 * statusCode: SUCCESS (a rail was selected) or NO_ROUTE (nothing eligible). Errors - including
 * an unsupported payment type - come back as FAIL via the exception handler.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoutingService {

    private final RoutingContextBuilder contextBuilder;
    private final RouteEligibilityEngine engine;

    public RoutingResponse route(RoutingRequest request) {
        log.info("Routing request msgId={} customerId={} paymentType={}",
                request.msgId(), request.customerId(), request.paymentType());

        RoutingContext context = contextBuilder.build(request);
        RoutingDecision decision = engine.evaluate(context);

        boolean routed = decision.selectedRoute() != null;
        String statusCode = routed ? Constants.STATUS_SUCCESS : Constants.STATUS_NO_ROUTE;

        return new RoutingResponse(
                MDC.get(Constants.TRACE_ID_MDC_KEY),
                OffsetDateTime.now(),
                request.msgId(),
                request.customerId(),
                statusCode,
                decision.selectedRoute(),
                decision.reason(),
                decision.evaluationTrail(),
                null,
                null);
    }
}
