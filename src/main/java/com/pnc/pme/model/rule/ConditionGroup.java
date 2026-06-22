package com.pnc.pme.model.rule;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * A group of conditions. When {@code matchAll} is true all conditions must pass (AND);
 * when false any condition passing is enough (OR). Multiple groups are combined with OR.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ConditionGroup(
        String groupId,
        boolean matchAll,
        List<Condition> conditions) {
}
