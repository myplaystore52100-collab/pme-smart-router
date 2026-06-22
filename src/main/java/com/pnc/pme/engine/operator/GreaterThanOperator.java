package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class GreaterThanOperator implements OperatorStrategy {

    @Override
    public Operator operator() {
        return Operator.GREATER_THAN;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        if (fieldValue == null) {
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                    condition.field() + " is null, expected > " + condition.value());
        }
        BigDecimal actual = OperatorSupport.toBigDecimal(fieldValue, condition.field());
        BigDecimal threshold = new BigDecimal(condition.value());
        if (actual.compareTo(threshold) > 0) {
            return EvaluationResult.pass();
        }
        return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                condition.field() + " " + actual + " is not greater than " + threshold);
    }
}
