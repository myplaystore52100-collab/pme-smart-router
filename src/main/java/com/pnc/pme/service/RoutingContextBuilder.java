package com.pnc.pme.service;

import com.pnc.pme.config.RoutingProperties;
import com.pnc.pme.constant.Constants;
import com.pnc.pme.exception.CustomerInactiveException;
import com.pnc.pme.exception.CustomerNotFoundException;
import com.pnc.pme.exception.UnsupportedPaymentTypeException;
import com.pnc.pme.exception.ServiceNotReadyException;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.domain.AbaDocument;
import com.pnc.pme.model.domain.ConfigDocument;
import com.pnc.pme.model.domain.CustomerProfile;
import com.pnc.pme.model.request.RoutingRequest;
import com.pnc.pme.repository.AbaRepository;
import com.pnc.pme.repository.ConfigRepository;
import com.pnc.pme.repository.CustomerProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Gathers everything the engine needs for one request into a single context object:
 * the active data version, the customer's profile, the ABA records for the routing
 * number, and the current US/Eastern time fields.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoutingContextBuilder {

    private final ConfigRepository configRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final AbaRepository abaRepository;
    private final HolidayCalendarService holidayCalendarService;
    private final RoutingProperties routingProperties;

    public RoutingContext build(RoutingRequest request) {
        ConfigDocument config = configRepository.findById(Constants.CONFIG_DOCUMENT_ID)
                .orElseThrow(() -> new ServiceNotReadyException("Routing data not yet loaded"));

        Integer customerVersion = config.getCustomerProfileActiveVersion();
        if (customerVersion == null) {
            throw new ServiceNotReadyException("Customer profile data not yet loaded");
        }

        CustomerProfile profile = customerProfileRepository
                .findByCustomerIdAndVersion(request.customerId(), customerVersion)
                .orElseThrow(() -> new CustomerNotFoundException(
                        "Customer not found: " + request.customerId()));

        if (!Constants.FLAG_YES.equalsIgnoreCase(profile.getActiveFlag())) {
            throw new CustomerInactiveException("Customer is inactive: " + request.customerId());
        }

        // Pick the ordered list of rails to try. Intelligent routing ON -> the customer's
        // sequence (payment type ignored). OFF -> the rails mapped to the incoming payment
        // type in payment-type-routes. Unknown payment type on the OFF path -> FAIL.
        boolean intelligentRoutingEnabled =
                Constants.FLAG_YES.equalsIgnoreCase(profile.getIntelligentRoutingEnabled());
        List<String> rails = resolveRails(request, profile, intelligentRoutingEnabled);

        Map<String, AbaDocument> abaByPaymentType = new HashMap<>();
        if (StringUtils.hasText(request.aba()) && config.getAbaActiveVersion() != null) {
            List<AbaDocument> abaRecords = abaRepository
                    .findByRoutingNumberAndVersion(request.aba(), config.getAbaActiveVersion());
            for (AbaDocument aba : abaRecords) {
                if (aba.getPaymentType() != null) {
                    abaByPaymentType.put(aba.getPaymentType().toUpperCase(), aba);
                }
            }
        }

        ZoneId zone = ZoneId.of(routingProperties.timezone());
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDate today = now.toLocalDate();
        DayOfWeek dow = now.getDayOfWeek();
        String holidayCountry = routingProperties.holidayCountry();
        boolean isHoliday = holidayCalendarService.isHoliday(
                holidayCountry, today.toString(), config.getHolidayActiveVersion());
        boolean isWeekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        boolean isWeekday = !isWeekend && !isHoliday;

        return RoutingContext.builder()
                .msgId(request.msgId())
                .customerId(request.customerId())
                .aba(request.aba())
                .cd(request.cd())
                .txnAmt(request.txnAmt())
                .txnCcy(request.txnCcy())
                .txnDate(request.txnDate())
                .intelligentRoutingEnabled(intelligentRoutingEnabled)
                .routingSequence(rails)
                .preferredRoute(profile.getPreferredRoute())
                .customerTier(profile.getCustomerTier())
                .region(profile.getRegion())
                .abaByPaymentType(abaByPaymentType)
                .currentTime(now.toLocalTime())
                .currentDay(dow.name().substring(0, 3))
                .currentDateTime(now)
                .weekday(isWeekday)
                .holiday(isHoliday)
                .weekendOrHoliday(isWeekend || isHoliday)
                .build();
    }

    private List<String> resolveRails(RoutingRequest request, CustomerProfile profile,
                                      boolean intelligentRoutingEnabled) {
        if (intelligentRoutingEnabled) {
            return profile.getRoutingSequence();
        }
        // Payment-type routing: look up the rails for the incoming payment type.
        String key = request.paymentType() == null ? ""
                : request.paymentType().trim().toLowerCase(Locale.ROOT);
        List<String> rails = routingProperties.paymentTypeRoutes() == null ? null
                : routingProperties.paymentTypeRoutes().get(key);
        if (rails == null || rails.isEmpty()) {
            throw new UnsupportedPaymentTypeException(
                    "No rails configured for payment type: " + request.paymentType());
        }
        return rails;
    }
}
