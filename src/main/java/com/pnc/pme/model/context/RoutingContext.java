package com.pnc.pme.model.context;

import com.pnc.pme.model.domain.AbaDocument;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * Flat context built once per routing request and passed to the engine.
 *
 * <p>ABA records are keyed by uppercased payment type. Because the engine evaluates
 * one route at a time, it sets {@code activeAbaRecord} to the record matching the
 * route's declared abaPaymentType before evaluating that route's conditions. The
 * FieldResolver then resolves ABA-source fields from {@code activeAbaRecord}.</p>
 */
@Getter
@Builder
public class RoutingContext {

    // REQUEST source
    private final String msgId;
    private final String customerId;
    private final String aba;
    private final String cd;
    private final BigDecimal txnAmt;
    private final String txnCcy;
    private final String txnDate;

    // CUSTOMER source
    private final List<String> routingSequence;
    private final String preferredRoute;
    private final String customerTier;
    private final String region;

    // ABA source (per payment type, uppercased keys)
    private final Map<String, AbaDocument> abaByPaymentType;

    // SYSTEM source
    private final LocalTime currentTime;
    private final String currentDay;
    private final LocalDateTime currentDateTime;
    private final boolean weekday;
    private final boolean holiday;
    private final boolean weekendOrHoliday;

    // The ABA record for whichever route the engine is checking right now. The engine
    // sets this before each route (one request is handled on one thread). Stays null if
    // the routing number doesn't have a record for that route's payment type.
    private AbaDocument activeAbaRecord;

    /** Selects the ABA record for the given payment type as the active record. */
    private boolean intelligentRoutingEnabled;

    public void selectActiveAbaRecord(String abaPaymentType) {
        if (abaPaymentType == null || abaByPaymentType == null) {
            this.activeAbaRecord = null;
            return;
        }
        this.activeAbaRecord = abaByPaymentType.get(abaPaymentType.toUpperCase());
    }
}
