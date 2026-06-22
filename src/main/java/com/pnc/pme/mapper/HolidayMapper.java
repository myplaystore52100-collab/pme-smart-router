package com.pnc.pme.mapper;

import com.pnc.pme.model.domain.Holiday;
import com.pnc.pme.prs.HolidayBean;
import org.springframework.stereotype.Component;

/**
 * Maps a PRS holiday record into our versioned document.
 *
 * holidayDate comes as "2026-12-25-05:00" (date plus an offset, no time), so the date is the
 * first 10 characters. The id is the business key country:date:version - what we look up by.
 */
@Component
public class HolidayMapper {

    public Holiday toInternal(HolidayBean bean, Integer version) {
        String date = datePart(bean.getHolidayDate());
        String country = bean.getIsoCountryCode();
        return Holiday.builder()
                .id(country + ":" + date + ":" + version)
                .date(date)
                .country(country)
                .version(version)
                .prsId(bean.getId())
                .dayOfWeek(bean.getDayOfWeek())
                .build();
    }

    public String datePart(String holidayDate) {
        if (holidayDate == null || holidayDate.length() < 10) {
            return null;
        }
        return holidayDate.substring(0, 10);
    }
}
