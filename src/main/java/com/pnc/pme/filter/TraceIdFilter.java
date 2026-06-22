package com.pnc.pme.filter;

import com.pnc.pme.constant.Constants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Router V2 owns the trace id and sends it in X-Trace-Id. We do NOT generate one - if it's
 * present we drop it in the MDC so every log line for the request carries it, and echo it
 * back on the response. The /route endpoint requires the header and rejects the call if it's
 * missing (SRP-0008); that check lives on the controller so the error goes through the normal
 * response envelope. Runs first so the id is in the MDC before anything else logs.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String traceId = request.getHeader(Constants.TRACE_ID_HEADER);
        boolean present = StringUtils.hasText(traceId);
        if (present) {
            MDC.put(Constants.TRACE_ID_MDC_KEY, traceId);
            response.setHeader(Constants.TRACE_ID_HEADER, traceId);
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (present) {
                MDC.remove(Constants.TRACE_ID_MDC_KEY);
            }
        }
    }
}
