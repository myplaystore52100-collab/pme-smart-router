package com.pnc.pme.prs;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * One holiday record from the PRS holiday API. holidayDate comes as e.g. "2026-12-25-05:00"
 * (date plus an offset, no time), so the date portion is the first 10 characters.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class HolidayBean {
    private String id;
    private String holidayDate;
    private String dayOfWeek;
    private String isoCountryCode;
    private String countryName;
    private String currencyCode;
}
