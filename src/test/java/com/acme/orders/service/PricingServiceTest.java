package com.acme.orders.service;

import com.acme.orders.domain.Coupon;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    private final PricingService pricingService = new PricingService(
            Clock.fixed(TODAY.atStartOfDay(ZONE).plusHours(12).toInstant(), ZONE));

    @Test
    void couponIsValidOnItsExpiryDate() {
        Coupon coupon = new Coupon("LASTDAY15", 15, TODAY);

        assertThatCode(() -> pricingService.validate(coupon)).doesNotThrowAnyException();
    }

    @Test
    void couponIsValidBeforeItsExpiryDate() {
        Coupon coupon = new Coupon("FUTURE10", 10, TODAY.plusDays(1));

        assertThatCode(() -> pricingService.validate(coupon)).doesNotThrowAnyException();
    }

    @Test
    void couponIsRejectedAfterItsExpiryDate() {
        Coupon coupon = new Coupon("EXPIRED20", 20, TODAY.minusDays(1));

        assertThatThrownBy(() -> pricingService.validate(coupon))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("EXPIRED20 is expired");
    }
}
