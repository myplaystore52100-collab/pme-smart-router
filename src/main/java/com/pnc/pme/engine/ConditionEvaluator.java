package com.pnc.pme.engine;

import com.pnc.pme.engine.operator.OperatorStrategy;
import com.pnc.pme.exception.UnsupportedOperatorException;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Runs a single condition: grab the field value, then hand it to the right operator.
 * Operators are wired in as a map keyed by the Operator enum, so there's no switch to
 * touch when we add one.
 */
@Component
public class ConditionEvaluator {

    private final FieldResolver fieldResolver;
    private final Map<Operator, OperatorStrategy> strategies = new EnumMap<>(Operator.class);

    public ConditionEvaluator(FieldResolver fieldResolver, List<OperatorStrategy> operatorStrategies) {
        this.fieldResolver = fieldResolver;
        for (OperatorStrategy strategy : operatorStrategies) {
            strategies.put(strategy.operator(), strategy);
        }
    }

    public EvaluationResult evaluate(Condition condition, RoutingContext context) {
        OperatorStrategy strategy = strategies.get(condition.operator());
        if (strategy == null) {
            throw new UnsupportedOperatorException("No strategy for operator: " + condition.operator());
        }
        Object fieldValue = fieldResolver.resolve(condition.field(), condition.source(), context);
        return strategy.evaluate(fieldValue, condition, context);
    }

    /** Exposed for the RuleValidator to confirm an operator is supported. */
    public boolean supports(Operator operator) {
        return strategies.containsKey(operator);
    }
}
