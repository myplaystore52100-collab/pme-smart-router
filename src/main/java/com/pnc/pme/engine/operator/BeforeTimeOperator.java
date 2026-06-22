package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Component
public class BeforeTimeOperator implements OperatorStrategy {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    @Override
    public Operator operator() {
        return Operator.BEFORE_TIME;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        LocalTime now = context.getCurrentTime();
        if (now == null) {
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED, "current time unavailable");
        }
        LocalTime cutoff = LocalTime.parse(condition.value(), HH_MM);
        if (now.isBefore(cutoff)) {
            return EvaluationResult.pass();
        }
        return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                "current time " + now + " is not before cutoff " + cutoff);
    }
}
