package com.pnc.pme.engine;

import com.pnc.pme.engine.operator.*;
import com.pnc.pme.model.context.RoutingContext;
import com.pnc.pme.model.domain.AbaDocument;
import com.pnc.pme.model.response.RoutingDecision;
import com.pnc.pme.model.rule.Condition;
import com.pnc.pme.model.rule.ConditionGroup;
import com.pnc.pme.model.rule.RouteRule;
import com.pnc.pme.model.enums.Operator;
import com.pnc.pme.model.enums.Source;
import com.pnc.pme.service.RuleLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class RouteEligibilityEngineTest {

    private RuleLoader ruleLoader;
    private RouteEligibilityEngine engine;

    @BeforeEach
    void setUp() {
        ruleLoader = Mockito.mock(RuleLoader.class);
        FieldResolver resolver = new FieldResolver();
        ConditionEvaluator evaluator = new ConditionEvaluator(resolver, List.of(
                new EqualsOperator(), new NotEqualsOperator(), new GreaterThanOperator(),
                new LessThanOperator(), new LessThanFieldOperator(resolver),
                new BeforeTimeOperator(), new AfterTimeOperator(), new IsWeekdayOperator(),
                new IsWeekendOrHolidayOperator(), new InTimeWindowOperator()));
        engine = new RouteEligibilityEngine(ruleLoader, evaluator);
    }

    private RouteRule rtpRule() {
        return new RouteRule("RTP", "RTP", true, List.of(
                new ConditionGroup("RTP_EXTERNAL", true, List.of(
                        new Condition("pncAba", Source.ABA, Operator.EQUALS, "Y", "pnc", null),
                        new Condition("txnAmt", Source.REQUEST, Operator.LESS_THAN_FIELD, "maxLimit", "limit", null)))));
    }

    private RouteRule wireRule() {
        return new RouteRule("WIRE", "FedWire", true, List.of(
                new ConditionGroup("WIRE_STANDARD", true, List.of(
                        new Condition("txnAmt", Source.REQUEST, Operator.GREATER_THAN, "0", "pos", null)))));
    }

    @Test
    void shouldFallThrough_whenFirstRouteHasNoAbaRecord() {
        when(ruleLoader.findByRouteId("RTP")).thenReturn(rtpRule());
        when(ruleLoader.findByRouteId("WIRE")).thenReturn(wireRule());

        // No RTP ABA record, only FedWire present
        RoutingContext ctx = RoutingContext.builder()
                .routingSequence(List.of("RTP", "WIRE"))
                .txnAmt(new BigDecimal("5000"))
                .abaByPaymentType(Map.of("FEDWIRE",
                        AbaDocument.builder().paymentType("FedWire").build()))
                .build();

        RoutingDecision decision = engine.evaluate(ctx);

        assertThat(decision.selectedRoute()).isEqualTo("WIRE");
        assertThat(decision.evaluationTrail()).hasSize(2);
        assertThat(decision.evaluationTrail().get(0).route()).isEqualTo("RTP");
        assertThat(decision.evaluationTrail().get(0).eligible()).isFalse();
    }

    @Test
    void shouldReturnNoRoute_whenAllFail() {
        when(ruleLoader.findByRouteId("RTP")).thenReturn(rtpRule());

        RoutingContext ctx = RoutingContext.builder()
                .routingSequence(List.of("RTP"))
                .txnAmt(new BigDecimal("5000"))
                .abaByPaymentType(Map.of()) // no records at all
                .build();

        RoutingDecision decision = engine.evaluate(ctx);
        assertThat(decision.selectedRoute()).isNull();
        assertThat(decision.evaluationTrail()).isNotEmpty();
    }
}
