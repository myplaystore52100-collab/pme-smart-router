package com.pnc.pme.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

/**
 * Typed binding for routing.* properties.
 *
 * paymentTypeRoutes maps an incoming payment type to the ordered list of rails to try when
 * the customer is NOT on intelligent routing (payment-type routing). We maintain this; nobody
 * sends it. Most types are a single rail; "instant" is two in order (RTP then FedNow).
 */
@ConfigurationProperties(prefix = "routing")
public record RoutingProperties(Rules rules, String timezone, String holidayCountry,
                                Map<String, List<String>> paymentTypeRoutes) {

    public record Rules(String path) {
    }
}
