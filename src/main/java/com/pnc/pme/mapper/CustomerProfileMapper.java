package com.pnc.pme.mapper;

import com.pnc.pme.model.domain.CustomerProfile;
import com.pnc.pme.prs.PrsCustomerProfileDto;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Maps a PRS customer row onto the document we store. Shared by the refresh job and the
 * Kafka consumer so both paths produce the same shape.
 */
@Component
public class CustomerProfileMapper {

    public CustomerProfile toInternal(PrsCustomerProfileDto dto, Integer version) {
        return CustomerProfile.builder()
                .id(dto.getCustomerId() + ":" + version)
                .customerId(dto.getCustomerId())
                .version(version)
                .activeFlag(dto.getActiveFlag())
                .intelligentRoutingEnabled(dto.getIntelligentRoutingEnabled())
                .routingSequence(dto.getRoutingSequence())
                .preferredRoute(dto.getPreferredRoute())
                .customerName(dto.getCustomerName())
                .customerTier(dto.getCustomerTier())
                .region(dto.getRegion())
                .country(dto.getCountry())
                .segment(dto.getSegment())
                .status(dto.getStatus())
                .relationshipManager(dto.getRelationshipManager())
                .onboardingDate(dto.getOnboardingDate())
                .refreshedAt(LocalDateTime.now())
                .build();
    }
}
