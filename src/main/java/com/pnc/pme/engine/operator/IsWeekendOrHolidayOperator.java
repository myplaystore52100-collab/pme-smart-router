package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import org.springframework.stereotype.Component;

@Component
public class IsWeekendOrHolidayOperator implements OperatorStrategy {

    @Override
    public Operator operator() {
        return Operator.IS_WEEKEND_OR_HOLIDAY;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        if (context.isWeekendOrHoliday()) {
            return EvaluationResult.pass();
        }
        return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                "today is not a weekend or holiday");
    }
}
