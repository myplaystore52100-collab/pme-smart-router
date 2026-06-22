package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import org.springframework.stereotype.Component;

@Component
public class NotEqualsOperator implements OperatorStrategy {

    @Override
    public Operator operator() {
        return Operator.NOT_EQUALS;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        if (fieldValue == null) {
            // Cannot confirm inequality against a missing value; fail cleanly.
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                    condition.field() + " is null, cannot confirm not-equals " + condition.value());
        }
        if (!fieldValue.toString().equalsIgnoreCase(condition.value())) {
            return EvaluationResult.pass();
        }
        return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                condition.field() + " must not equal " + condition.value());
    }
}
