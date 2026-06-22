package com.pnc.pme.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pnc.pme.config.RoutingProperties;
import com.pnc.pme.model.rule.RouteRule;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads every *-rule.json off the classpath at startup and keeps the active ones in
 * memory. If a file won't parse we fail the boot rather than limp along with half the rules.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RuleLoader {

    private final RoutingProperties routingProperties;
    private final ObjectMapper objectMapper;
    private final Map<String, RouteRule> rulesByRouteId = new HashMap<>();

    @PostConstruct
    public void load() {
        rulesByRouteId.clear();
        try {
            String pattern = "classpath:rules/*" + "-rule.json";
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(pattern);
            for (Resource resource : resources) {
                try (InputStream in = resource.getInputStream()) {
                    RouteRule rule = objectMapper.readValue(in, RouteRule.class);
                    if (rule.active()) {
                        rulesByRouteId.put(rule.routeId(), rule);
                        log.info("Loaded rule: {} (abaPaymentType={})", rule.routeId(), rule.abaPaymentType());
                    } else {
                        log.info("Skipped inactive rule: {}", rule.routeId());
                    }
                }
            }
            log.info("Loaded {} active rules", rulesByRouteId.size());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load rule files", ex);
        }
    }

    public RouteRule findByRouteId(String routeId) {
        return rulesByRouteId.get(routeId);
    }

    public Map<String, RouteRule> allRules() {
        return Map.copyOf(rulesByRouteId);
    }
}
