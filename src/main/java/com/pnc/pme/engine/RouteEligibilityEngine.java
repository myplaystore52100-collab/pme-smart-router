package com.pnc.pme.engine;

import com.pnc.pme.exception.NoRoutingSequenceException;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.RouteStatus;
import com.pnc.pme.model.response.RouteTrailEntry;
import com.pnc.pme.model.response.RoutingDecision;
import com.pnc.pme.model.rule.ConditionGroup;
import com.pnc.pme.model.rule.Condition;
import com.pnc.pme.model.rule.RouteRule;
import com.pnc.pme.service.RuleLoader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Goes through the customer's routing sequence in order and returns the first route that
 * passes its rules. There's nothing route-specific in here - everything a route needs is
 * in its JSON rule, and its abaPaymentType decides which ABA record we check it against.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteEligibilityEngine {

    private final RuleLoader ruleLoader;
    private final ConditionEvaluator conditionEvaluator;

    public RoutingDecision evaluate(RoutingContext context) {
        List<String> sequence = context.getRoutingSequence();
        if (sequence == null || sequence.isEmpty()) {
            throw new NoRoutingSequenceException("Customer has no routing sequence defined");
        }

        List<RouteTrailEntry> trail = new ArrayList<>();
        int position = 0;
        for (String routeId : sequence) {
            position++;
            RouteRule rule = ruleLoader.findByRouteId(routeId);

            if (rule == null || !rule.active()) {
                log.debug("Route {} skipped (missing or inactive rule)", routeId);
                trail.add(new RouteTrailEntry(routeId, position, false, RouteStatus.SKIPPED,
                        FailReasonType.SKIPPED, "no active rule definition"));
                continue;
            }

            context.selectActiveAbaRecord(rule.abaPaymentType());
            GroupEvaluationResult result = evaluateGroups(rule, context);

            if (result.passed()) {
                trail.add(new RouteTrailEntry(routeId, position, true, RouteStatus.PASSED, null, null));
                log.info("Routing via {}", routeId);
                return RoutingDecision.routed(routeId, trail);
            }

            trail.add(new RouteTrailEntry(routeId, position, false, RouteStatus.FAILED,
                    result.failReasonType(), result.reason()));
        }

        log.info("No eligible route found");
        return RoutingDecision.noRoute(trail);
    }

    // A route is eligible if ANY of its groups passes (groups are OR'd together).
    private GroupEvaluationResult evaluateGroups(RouteRule rule, RoutingContext context) {
        if (rule.conditionGroups() == null || rule.conditionGroups().isEmpty()) {
            return GroupEvaluationResult.fail(FailReasonType.CONDITION_FAILED, "no condition groups");
        }
        GroupEvaluationResult mostInformative = null;
        int bestPassCount = -1;

        for (ConditionGroup group : rule.conditionGroups()) {
            GroupEvalDetail detail = evaluateGroup(group, context);
            if (detail.passed()) {
                return GroupEvaluationResult.pass();
            }
            // If nothing passes, report the failure from whichever group got furthest -
            // that's usually the most useful one to show.
            if (detail.passedCount() > bestPassCount) {
                bestPassCount = detail.passedCount();
                mostInformative = GroupEvaluationResult.fail(detail.failReasonType(), detail.reason());
            }
        }
        return mostInformative != null ? mostInformative
                : GroupEvaluationResult.fail(FailReasonType.CONDITION_FAILED, "all groups failed");
    }

    // Within a group: every condition must pass if matchAll is set, otherwise any one will do.
    private GroupEvalDetail evaluateGroup(ConditionGroup group, RoutingContext context) {
        List<Condition> conditions = group.conditions();
        if (conditions == null || conditions.isEmpty()) {
            return new GroupEvalDetail(false, 0, FailReasonType.CONDITION_FAILED, "empty group");
        }

        if (group.matchAll()) {
            int passed = 0;
            for (Condition condition : conditions) {
                EvaluationResult r = conditionEvaluator.evaluate(condition, context);
                if (!r.passed()) {
                    return new GroupEvalDetail(false, passed, r.failReasonType(), r.reason());
                }
                passed++;
            }
            return new GroupEvalDetail(true, passed, null, null);
        } else {
            EvaluationResult last = null;
            for (Condition condition : conditions) {
                EvaluationResult r = conditionEvaluator.evaluate(condition, context);
                if (r.passed()) {
                    return new GroupEvalDetail(true, 1, null, null);
                }
                last = r;
            }
            return new GroupEvalDetail(false, 0,
                    last != null ? last.failReasonType() : FailReasonType.CONDITION_FAILED,
                    last != null ? last.reason() : "no condition matched");
        }
    }

    // Result of checking one group: did it pass, and if not, how far did it get and why.
    private record GroupEvalDetail(boolean passed, int passedCount,
                                   FailReasonType failReasonType, String reason) {
    }
}
