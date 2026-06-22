package com.pnc.pme.controller;

import com.pnc.pme.service.CustomerProfileRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Kicks off a full customer-profile reload from PRS.
 */
@RestController
@RequestMapping("/smart-router/v1/customer-profile/refresh")
@RequiredArgsConstructor
public class CustomerProfileRefreshController {

    private final CustomerProfileRefreshService refreshService;

    @PostMapping
    public Map<String, Object> refresh() {
        int count = refreshService.refresh();
        return Map.of("status", "OK", "recordsLoaded", count);
    }
}
