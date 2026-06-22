package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.engine.FieldResolver;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.enums.Source;
import com.pnc.pme.model.rule.Condition;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Strict less-than against another field resolved from the context (e.g. the ABA maxLimit).
 * The condition's value names the comparison field, resolved from the ABA source for this route.
 */
@Component
public class LessThanFieldOperator implements OperatorStrategy {

    private final FieldResolver fieldResolver;

    public LessThanFieldOperator(@Lazy FieldResolver fieldResolver) {
        this.fieldResolver = fieldResolver;
    }

    @Override
    public Operator operator() {
        return Operator.LESS_THAN_FIELD;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        if (fieldValue == null) {
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                    condition.field() + " is null");
        }
        Object compareTo = fieldResolver.resolve(condition.value(), Source.ABA, context);
        if (compareTo == null) {
            return EvaluationResult.fail(FailReasonType.ABA_NOT_ELIGIBLE,
                    "comparison field " + condition.value() + " not available");
        }
        BigDecimal actual = OperatorSupport.toBigDecimal(fieldValue, condition.field());
        BigDecimal limit = OperatorSupport.toBigDecimal(compareTo, condition.value());
        if (actual.compareTo(limit) < 0) {
            return EvaluationResult.pass();
        }
        return EvaluationResult.fail(FailReasonType.ABA_MAX_LIMIT,
                condition.field() + " " + actual + " exceeds " + condition.value() + " " + limit);
    }
}
