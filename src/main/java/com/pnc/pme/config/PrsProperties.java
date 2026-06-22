package com.pnc.pme.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed binding for prs.* properties: the Oracle datasource, the ABA HTTP API, and the
 * holiday HTTP API.
 */
@ConfigurationProperties(prefix = "prs")
public record PrsProperties(Datasource datasource, AbaApi abaApi, HolidayApi holidayApi) {

    public record Datasource(String url, String username, String password,
                             String driverClassName, String customerProfileView) {
    }

    public record AbaApi(String host, String endpoint, String tokenUrl,
                         String clientId, String clientSecret, String paymentTypes) {
    }

    public record HolidayApi(String host, String endpoint, String country) {
    }
}
