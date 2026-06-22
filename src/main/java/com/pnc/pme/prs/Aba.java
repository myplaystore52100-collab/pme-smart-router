package com.pnc.pme.prs;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The ABA record shape the PRS ABA API returns. maxLimit comes across as a String,
 * so we convert it to BigDecimal when mapping into our own document.
 *
 * This mirrors the shared PRS class; swap it for the published library type once it lands.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Aba {
    private String routingNumber;
    private String paymentType;
    private String name;
    private String addressLine1;
    private String city;
    private String state;
    private String zipCode;
    private String phoneNumber;
    private String pncAba;
    private String onUs;
    private String services;
    private String maxLimit;
    private String customerCode;
    private String alias;
}
