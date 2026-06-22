package com.pnc.pme.controller;

import com.pnc.pme.service.AbaRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Kicks off a full ABA reload from the PRS API.
 */
@RestController
@RequestMapping("/smart-router/v1/aba/refresh")
@RequiredArgsConstructor
public class AbaRefreshController {

    private final AbaRefreshService refreshService;

    @PostMapping
    public Map<String, Object> refresh() {
        int count = refreshService.refresh();
        return Map.of("status", "OK", "recordsLoaded", count);
    }
}
