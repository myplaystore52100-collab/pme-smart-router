package com.pnc.pme.engine;

import com.pnc.pme.exception.UnknownFieldException;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.domain.AbaDocument;
import com.pnc.pme.model.enums.Source;
import org.springframework.stereotype.Component;

/**
 * Looks up a condition's value from the context. The rule tells us the field name and
 * which bucket it comes from (request, customer, ABA or system-derived); this is the one
 * place that knows how to fetch each one.
 */
@Component
public class FieldResolver {

    // Pulls the value for a field off the context based on where it lives.
    // For ABA fields we read whichever record the engine picked for the route
    // it's currently checking (see RoutingContext.selectActiveAbaRecord).
    public Object resolve(String field, Source source, RoutingContext context) {
        return switch (source) {
            case REQUEST -> resolveRequest(field, context);
            case CUSTOMER -> resolveCustomer(field, context);
            case SYSTEM -> resolveSystem(field, context);
            case ABA -> resolveAba(field, context);
        };
    }

    private Object resolveRequest(String field, RoutingContext c) {
        return switch (field) {
            case "msgId" -> c.getMsgId();
            case "customerId" -> c.getCustomerId();
            case "aba" -> c.getAba();
            case "cd" -> c.getCd();
            case "txnAmt" -> c.getTxnAmt();
            case "txnCcy" -> c.getTxnCcy();
            case "txnDate" -> c.getTxnDate();
            default -> throw new UnknownFieldException("Unknown REQUEST field: " + field);
        };
    }

    private Object resolveCustomer(String field, RoutingContext c) {
        return switch (field) {
            case "routingSequence" -> c.getRoutingSequence();
            case "preferredRoute" -> c.getPreferredRoute();
            case "customerTier" -> c.getCustomerTier();
            case "region" -> c.getRegion();
            default -> throw new UnknownFieldException("Unknown CUSTOMER field: " + field);
        };
    }

    private Object resolveSystem(String field, RoutingContext c) {
        return switch (field) {
            case "currentTime" -> c.getCurrentTime();
            case "currentDay" -> c.getCurrentDay();
            case "currentDateTime" -> c.getCurrentDateTime();
            case "isWeekday" -> c.isWeekday();
            case "isHoliday" -> c.isHoliday();
            case "isWeekendOrHoliday" -> c.isWeekendOrHoliday();
            default -> throw new UnknownFieldException("Unknown SYSTEM field: " + field);
        };
    }

    private Object resolveAba(String field, RoutingContext c) {
        AbaDocument aba = c.getActiveAbaRecord();
        if (aba == null) {
            return null; // routing number does not support this route's payment type
        }
        return switch (field) {
            case "paymentType" -> aba.getPaymentType();
            case "pncAba" -> aba.getPncAba();
            case "services" -> aba.getServices();
            case "maxLimit" -> aba.getMaxLimit();
            case "onUs" -> aba.getOnUs();
            case "name" -> aba.getName();
            case "city" -> aba.getCity();
            case "state" -> aba.getState();
            default -> throw new UnknownFieldException("Unknown ABA field: " + field);
        };
    }
}
