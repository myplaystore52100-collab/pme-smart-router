package com.pnc.pme.model.rule;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.enums.Source;

import java.util.List;

/**
 * A single eligibility condition: resolve {@code field} from {@code source},
 * then apply {@code operator} against {@code value} (or {@code windows} for IN_TIME_WINDOW).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Condition(
        String field,
        Source source,
        Operator operator,
        String value,
        String description,
        List<TimeWindow> windows) {
}
