package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;

/**
 * One comparison operator (equals, less-than, in-time-window, etc.). Each lives in its
 * own class so adding a new one is just a new file. Important: if the field value is
 * null, return a clean fail - never throw and never let it slip through as a pass.
 */
public interface OperatorStrategy {

    Operator operator();

    EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context);
}
