package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.enums.Source;
import com.pnc.pme.model.rule.Condition;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class LessThanOperatorTest {

    private final LessThanOperator operator = new LessThanOperator();

    private Condition condition(String value) {
        return new Condition("txnAmt", Source.REQUEST, Operator.LESS_THAN, value, "test", null);
    }

    @Test
    void shouldPass_whenBelowLimit() {
        EvaluationResult r = operator.evaluate(new BigDecimal("999999"), condition("1000000"), null);
        assertThat(r.passed()).isTrue();
    }

    @Test
    void shouldFail_whenExactlyAtLimit() {
        EvaluationResult r = operator.evaluate(new BigDecimal("1000000"), condition("1000000"), null);
        assertThat(r.passed()).isFalse();
    }

    @Test
    void shouldFail_whenAboveLimit() {
        EvaluationResult r = operator.evaluate(new BigDecimal("1000001"), condition("1000000"), null);
        assertThat(r.passed()).isFalse();
    }

    @Test
    void shouldFailCleanly_whenNull() {
        EvaluationResult r = operator.evaluate(null, condition("1000000"), null);
        assertThat(r.passed()).isFalse();
    }
}
