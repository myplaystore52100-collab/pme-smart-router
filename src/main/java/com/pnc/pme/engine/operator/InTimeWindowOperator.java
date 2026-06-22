package com.pnc.pme.engine.operator;

import com.pnc.pme.engine.EvaluationResult;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.enums.FailReasonType;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.rule.Condition;
import com.pnc.pme.model.rule.TimeWindow;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Passes if the current datetime falls inside ANY configured window.
 * Day+time is converted to "minutes since start of week" (MON 00:00 = 0,
 * SUN 24:00 = 10080). Window membership is inclusive of start, exclusive of end.
 * This cleanly handles multi-day and midnight-crossing windows.
 */
@Component
public class InTimeWindowOperator implements OperatorStrategy {

    private static final int MINUTES_PER_DAY = 24 * 60;
    private static final int WEEK_END_MINUTE = 7 * MINUTES_PER_DAY; // 10080

    private static final Map<String, Integer> DAY_INDEX = Map.of(
            "MON", 0, "TUE", 1, "WED", 2, "THU", 3, "FRI", 4, "SAT", 5, "SUN", 6);

    @Override
    public Operator operator() {
        return Operator.IN_TIME_WINDOW;
    }

    @Override
    public EvaluationResult evaluate(Object fieldValue, Condition condition, RoutingContext context) {
        List<TimeWindow> windows = condition.windows();
        if (windows == null || windows.isEmpty()) {
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED, "no time windows defined");
        }
        LocalDateTime now = context.getCurrentDateTime();
        if (now == null) {
            return EvaluationResult.fail(FailReasonType.CONDITION_FAILED, "current datetime unavailable");
        }
        int current = toWeekMinutes(now);
        for (TimeWindow window : windows) {
            int start = parse(window.from());
            int end = parse(window.to());
            if (current >= start && current < end) {
                return EvaluationResult.pass();
            }
        }
        return EvaluationResult.fail(FailReasonType.CONDITION_FAILED,
                "current datetime " + now + " is outside all operating windows");
    }

    private int toWeekMinutes(LocalDateTime dateTime) {
        DayOfWeek dow = dateTime.getDayOfWeek(); // MONDAY=1..SUNDAY=7
        int dayIndex = dow.getValue() - 1;
        return dayIndex * MINUTES_PER_DAY + dateTime.getHour() * 60 + dateTime.getMinute();
    }

    /**
     * Parses "DAY HH:mm" into minutes since start of week.
     * "SUN 24:00" maps to the end of the week (10080), not 0.
     */
    private int parse(String token) {
        String[] parts = token.trim().split("\\s+");
        String day = parts[0].toUpperCase();
        String[] hm = parts[1].split(":");
        int hour = Integer.parseInt(hm[0]);
        int minute = Integer.parseInt(hm[1]);
        Integer dayIndex = DAY_INDEX.get(day);
        if (dayIndex == null) {
            throw new IllegalArgumentException("Invalid window day: " + day);
        }
        if (day.equals("SUN") && hour == 24 && minute == 0) {
            return WEEK_END_MINUTE;
        }
        return dayIndex * MINUTES_PER_DAY + hour * 60 + minute;
    }
}
