package com.pnc.pme.prs;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Customer profile row as read from the PRS Oracle view. Field names line up with the
 * view's column aliases so JdbcClient can map rows straight onto this type.
 *
 * These are placeholder fields until PRS publishes the real shared DTO; replace this
 * class with the published library type when it's available.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrsCustomerProfileDto {
    private String customerId;
    private String activeFlag;
    private String intelligentRoutingEnabled;
    private List<String> routingSequence;
    private String preferredRoute;
    private String customerName;
    private String customerTier;
    private String region;
    private String country;
    private String segment;
    private String status;
    private String relationshipManager;
    private String onboardingDate;
}
