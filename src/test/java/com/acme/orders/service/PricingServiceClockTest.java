package com.acme.orders.service;

import com.acme.orders.domain.Coupon;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PricingServiceClockTest {

    // 23:30 on 2026-03-09 in São Paulo, already 2026-03-10 in UTC.
    static final Instant NEAR_MIDNIGHT = Instant.parse("2026-03-10T02:30:00Z");

    final Coupon expiresMarch10 = new Coupon("C10", 10, LocalDate.of(2026, 3, 10));

    @Test
    void validatesAgainstTheClockZoneDate() {
        PricingService saoPaulo = new PricingService(Clock.fixed(NEAR_MIDNIGHT, ZoneId.of("America/Sao_Paulo")));

        assertDoesNotThrow(() -> saoPaulo.validate(expiresMarch10));
    }

    @Test
    void sameInstantInUtcIsAlreadyTheNextDay() {
        PricingService utc = new PricingService(Clock.fixed(NEAR_MIDNIGHT, ZoneId.of("UTC")));

        assertThrows(BusinessException.class, () -> utc.validate(expiresMarch10));
    }
}
