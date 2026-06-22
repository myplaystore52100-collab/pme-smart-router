package com.pnc.pme.model.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A customer's routing profile as stored in Mongo, one document per customer per version.
 *
 * PRS hasn't finalised the full field list yet, so the descriptive fields below are
 * placeholders to be reconciled with the real shared DTO when it's published. The fields
 * the engine actually relies on are routingSequence, preferredRoute and activeFlag; the
 * rest are stored so the document stays a faithful copy of the PRS record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "customer_profiles")
public class CustomerProfile {

    @Id
    private String id;

    // Composite business key
    private String customerId;
    private Integer version;

    // Driving fields for routing
    private String activeFlag;
    private String intelligentRoutingEnabled;   // Y/N - smart routing only runs when Y
    private List<String> routingSequence;
    private String preferredRoute;

    // Descriptive / reference fields (placeholders until PRS publishes the real set)
    private String customerName;
    private String customerTier;
    private String region;
    private String country;
    private String segment;
    private String status;
    private String relationshipManager;
    private String onboardingDate;

    // Bookkeeping
    private LocalDateTime refreshedAt;
}
