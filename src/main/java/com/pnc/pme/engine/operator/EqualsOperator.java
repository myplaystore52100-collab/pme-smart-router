package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import org.springframework.stereotype.Component;

@Component
public class EqualsOperator implements OperatorStrategy {

    @Override
    public Operator operator() {
        return Operator.EQUALS;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        if (fieldValue == null) {
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                    condition.field() + " is null, expected " + condition.value());
        }
        if (fieldValue.toString().equalsIgnoreCase(condition.value())) {
            return EvaluationResult.pass();
        }
        return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                condition.field() + " is " + fieldValue + ", expected " + condition.value());
    }
}
