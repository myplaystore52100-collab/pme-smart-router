package com.pnc.pme.model.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

/**
 * An ABA record as stored in Mongo. A single routing number has several of these,
 * one per payment type, since each rail has its own limit and flags.
 *
 * We keep every field PRS sends, not just the ones the rules look at. The refresh is
 * meant to be a full copy of the PRS data, so storing the lot keeps us aligned and
 * saves a schema change later if a new rule starts using, say, the address.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "aba_data")
public class AbaDocument {

    @Id
    private String id;

    // Composite business key
    private String routingNumber;
    private String paymentType;
    private Integer version;

    // Routing-relevant fields (used by the rules)
    private BigDecimal maxLimit;
    private String pncAba;
    private String onUs;
    private String services;

    // Descriptive fields (stored for completeness / audit, not used by rules today)
    private String name;
    private String addressLine1;
    private String city;
    private String state;
    private String zipCode;
    private String phoneNumber;
    private String customerCode;
    private String alias;
}
