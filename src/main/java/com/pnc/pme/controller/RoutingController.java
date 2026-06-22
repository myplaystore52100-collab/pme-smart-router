package com.pnc.pme.controller;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.model.request.RoutingRequest;
import com.pnc.pme.model.response.RoutingResponse;
import com.pnc.pme.service.RoutingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The routing decision endpoint. POST because Router V2 sends a JSON payment payload and we
 * don't want customer/amount data sitting in a URL.
 *
 * The trace id is mandatory and comes in on the X-Trace-Id header - Router V2 generates it,
 * we don't. Marking the header required means a missing one is rejected before we do any
 * work (handled as SRP-0008). The TraceIdFilter logs and echoes it.
 */
@RestController
@RequestMapping("/smart-router/v1/route")
@RequiredArgsConstructor
public class RoutingController {

    private final RoutingService routingService;

    @PostMapping
    public RoutingResponse route(
            @RequestHeader(Constants.TRACE_ID_HEADER) String traceId,
            @Valid @RequestBody RoutingRequest request) {
        return routingService.route(request);
    }
}
