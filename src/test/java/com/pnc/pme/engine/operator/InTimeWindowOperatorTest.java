package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.enums.Source;
import com.pnc.pme.model.rule.Condition;
import com.pnc.pme.model.rule.TimeWindow;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InTimeWindowOperatorTest {

    private final InTimeWindowOperator operator = new InTimeWindowOperator();

    private Condition chipsWindows() {
        return new Condition("currentDateTime", Source.SYSTEM, Operator.IN_TIME_WINDOW, null, "chips",
                List.of(
                        new TimeWindow("MON 00:00", "MON 17:45"),
                        new TimeWindow("MON 19:00", "TUE 17:45"),
                        new TimeWindow("TUE 19:00", "WED 17:45"),
                        new TimeWindow("WED 19:00", "THU 17:45"),
                        new TimeWindow("THU 19:00", "FRI 17:45"),
                        new TimeWindow("FRI 19:00", "SUN 24:00")));
    }

    private RoutingContext at(LocalDateTime dt) {
        return RoutingContext.builder().currentDateTime(dt).build();
    }

    @Test
    void shouldPass_mondayMorning() {
        // Monday 2026-06-01 09:00
        EvaluationResult r = operator.evaluate(null, chipsWindows(), at(LocalDateTime.of(2026, 6, 1, 9, 0)));
        assertThat(r.passed()).isTrue();
    }

    @Test
    void shouldFail_exactlyAtCloseBoundary_1745() {
        // Monday 17:45 is the exclusive end of the first window -> outside
        EvaluationResult r = operator.evaluate(null, chipsWindows(), at(LocalDateTime.of(2026, 6, 1, 17, 45)));
        assertThat(r.passed()).isFalse();
    }

    @Test
    void shouldPass_exactlyAtOpenBoundary_1900() {
        // Monday 19:00 is the inclusive start of the second window -> inside
        EvaluationResult r = operator.evaluate(null, chipsWindows(), at(LocalDateTime.of(2026, 6, 1, 19, 0)));
        assertThat(r.passed()).isTrue();
    }

    @Test
    void shouldPass_saturdayInsideWeekendWindow() {
        // Saturday 2026-06-06 12:00 is inside FRI 19:00 - SUN 24:00
        EvaluationResult r = operator.evaluate(null, chipsWindows(), at(LocalDateTime.of(2026, 6, 6, 12, 0)));
        assertThat(r.passed()).isTrue();
    }

    @Test
    void shouldFail_inTheClosedGap() {
        // Monday 18:00 is in the closed gap between windows -> outside
        EvaluationResult r = operator.evaluate(null, chipsWindows(), at(LocalDateTime.of(2026, 6, 1, 18, 0)));
        assertThat(r.passed()).isFalse();
    }
}
