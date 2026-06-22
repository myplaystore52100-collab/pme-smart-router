package com.pnc.pme.controller;

import com.pnc.pme.service.HolidayRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Triggers a full holiday-calendar reload from the PRS holiday API. Works exactly like the ABA
 * and customer refreshes (versioned, clean-slate). Run it after a deploy and at least once a
 * year so the upcoming year's holidays are loaded.
 */
@RestController
@RequestMapping("/smart-router/v1/holiday/refresh")
@RequiredArgsConstructor
public class HolidayRefreshController {

    private final HolidayRefreshService holidayRefreshService;

    @PostMapping
    public Map<String, Object> refresh() {
        int count = holidayRefreshService.refresh();
        return Map.of("status", "ok", "holidaysLoaded", count);
    }
}
