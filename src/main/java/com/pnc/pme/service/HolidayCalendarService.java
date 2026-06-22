package com.pnc.pme.service;

import com.pnc.pme.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Answers "is this date a holiday" against the active holiday version, the same way the rest
 * of the data is read - straight from Mongo, scoped to the active version the config document
 * points at. No startup load and no in-memory copy, so every instance sees the new calendar
 * the moment a refresh flips the version (just like ABA and customer data).
 */
@Service
@RequiredArgsConstructor
public class HolidayCalendarService {

    private final HolidayRepository holidayRepository;

    public boolean isHoliday(String country, String date, Integer activeVersion) {
        if (activeVersion == null || country == null || date == null) {
            return false;
        }
        return holidayRepository.existsByCountryAndDateAndVersion(country, date, activeVersion);
    }
}
