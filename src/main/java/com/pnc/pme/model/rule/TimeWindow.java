package com.pnc.pme.model.rule;

/**
 * A single operating window for IN_TIME_WINDOW, e.g. from "MON 00:00" to "MON 17:45".
 * Day is a 3-letter uppercase abbreviation (MON..SUN); time is 24-hour HH:mm.
 */
public record TimeWindow(String from, String to) {
}
