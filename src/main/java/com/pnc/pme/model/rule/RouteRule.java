package com.pnc.pme.model.rule;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * A payment route rule loaded from a *-rule.json file.
 * {@code abaPaymentType} selects which ABA record (per payment type) the engine
 * resolves ABA-source fields from when evaluating this route.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RouteRule(
        String routeId,
        String abaPaymentType,
        boolean active,
        List<ConditionGroup> conditionGroups) {
}
