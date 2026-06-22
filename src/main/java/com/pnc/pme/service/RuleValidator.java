package com.pnc.pme.service;

import com.pnc.pme.engine.ConditionEvaluator;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import com.pnc.pme.model.rule.ConditionGroup;
import com.pnc.pme.model.rule.RouteRule;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;

/**
 * Checks every loaded rule at startup and stops the app if one is broken - an unknown
 * field, a bad operator, a missing value, a malformed time window. Better to find out at
 * deploy than on a live request.
 */
@Slf4j
@Component
@Order(100)
@RequiredArgsConstructor
public class RuleValidator {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> VALID_DAYS = Set.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final RuleLoader ruleLoader;
    private final ConditionEvaluator conditionEvaluator;

    @PostConstruct
    public void validate() {
        Set<String> seenRouteIds = new HashSet<>();
        for (RouteRule rule : ruleLoader.allRules().values()) {
            if (rule.routeId() == null || rule.routeId().isBlank()) {
                throw new IllegalStateException("Rule has empty routeId");
            }
            if (!seenRouteIds.add(rule.routeId())) {
                throw new IllegalStateException("Duplicate routeId: " + rule.routeId());
            }
            if (rule.conditionGroups() == null || rule.conditionGroups().isEmpty()) {
                throw new IllegalStateException("Rule " + rule.routeId() + " has no condition groups");
            }
            for (ConditionGroup group : rule.conditionGroups()) {
                if (group.conditions() == null || group.conditions().isEmpty()) {
                    throw new IllegalStateException(
                            "Rule " + rule.routeId() + " group " + group.groupId() + " has no conditions");
                }
                for (Condition condition : group.conditions()) {
                    validateCondition(rule.routeId(), condition);
                }
            }
        }
        log.info("All {} rules passed startup validation", seenRouteIds.size());
    }

    private void validateCondition(String routeId, Condition condition) {
        if (condition.field() == null || condition.field().isBlank()) {
            throw new IllegalStateException("Rule " + routeId + " has a condition with no field");
        }
        if (condition.source() == null) {
            throw new IllegalStateException(
                    "Rule " + routeId + " field " + condition.field() + " has no source");
        }
        Operator op = condition.operator();
        if (op == null || !conditionEvaluator.supports(op)) {
            throw new IllegalStateException(
                    "Rule " + routeId + " field " + condition.field() + " has unsupported operator");
        }
        switch (op) {
            case EQUALS, NOT_EQUALS, GREATER_THAN, LESS_THAN, LESS_THAN_FIELD -> requireValue(routeId, condition);
            case BEFORE_TIME, AFTER_TIME -> {
                requireValue(routeId, condition);
                parseTime(routeId, condition.value());
            }
            case IN_TIME_WINDOW -> validateWindows(routeId, condition);
            case IS_WEEKDAY, IS_WEEKEND_OR_HOLIDAY -> {
                // no value needed
            }
        }
        if (op == Operator.GREATER_THAN || op == Operator.LESS_THAN) {
            requireNumeric(routeId, condition);
        }
    }

    private void requireValue(String routeId, Condition condition) {
        if (condition.value() == null || condition.value().isBlank()) {
            throw new IllegalStateException(
                    "Rule " + routeId + " field " + condition.field()
                            + " operator " + condition.operator() + " requires a value");
        }
    }

    private void requireNumeric(String routeId, Condition condition) {
        try {
            new java.math.BigDecimal(condition.value());
        } catch (NumberFormatException ex) {
            throw new IllegalStateException(
                    "Rule " + routeId + " field " + condition.field() + " value is not numeric");
        }
    }

    private void parseTime(String routeId, String value) {
        try {
            LocalTime.parse(value, HH_MM);
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Rule " + routeId + " has invalid time value: " + value);
        }
    }

    private void validateWindows(String routeId, Condition condition) {
        if (condition.windows() == null || condition.windows().isEmpty()) {
            throw new IllegalStateException(
                    "Rule " + routeId + " IN_TIME_WINDOW requires windows");
        }
        condition.windows().forEach(w -> {
            validateWindowToken(routeId, w.from());
            validateWindowToken(routeId, w.to());
        });
    }

    private void validateWindowToken(String routeId, String token) {
        if (token == null) {
            throw new IllegalStateException("Rule " + routeId + " has a null window bound");
        }
        String[] parts = token.trim().split("\\s+");
        if (parts.length != 2 || !VALID_DAYS.contains(parts[0].toUpperCase())) {
            throw new IllegalStateException(
                    "Rule " + routeId + " has invalid window token: " + token);
        }
        // Allow SUN 24:00 as a special end-of-week marker.
        if (!(parts[0].equalsIgnoreCase("SUN") && parts[1].equals("24:00"))) {
            parseTime(routeId, parts[1]);
        }
    }
}
