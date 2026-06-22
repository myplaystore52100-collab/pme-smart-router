package com.pnc.pme.mapper;

import com.pnc.pme.model.domain.AbaDocument;
import com.pnc.pme.prs.Aba;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

/**
 * Turns a PRS ABA record into the document we store. Same mapper is used by the refresh
 * job and the Kafka consumer so both write identical shapes.
 */
@Component
public class AbaMapper {

    public AbaDocument toInternal(Aba aba, Integer version) {
        return AbaDocument.builder()
                .id(buildId(aba, version))
                .routingNumber(aba.getRoutingNumber())
                .paymentType(aba.getPaymentType())
                .version(version)
                .maxLimit(parseAmount(aba.getMaxLimit()))
                .pncAba(aba.getPncAba())
                .onUs(aba.getOnUs())
                .services(aba.getServices())
                .name(aba.getName())
                .addressLine1(aba.getAddressLine1())
                .city(aba.getCity())
                .state(aba.getState())
                .zipCode(aba.getZipCode())
                .phoneNumber(aba.getPhoneNumber())
                .customerCode(aba.getCustomerCode())
                .alias(aba.getAlias())
                .build();
    }

    private String buildId(Aba aba, Integer version) {
        return aba.getRoutingNumber() + ":" + aba.getPaymentType() + ":" + version;
    }

    // maxLimit arrives as a String; treat blank or junk as "no limit set" rather than blowing up.
    private BigDecimal parseAmount(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
