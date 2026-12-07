package com.acme.orders;

import com.acme.orders.domain.Coupon;
import com.acme.orders.repository.CouponRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Seeds the coupons whose expiry is relative to "today". They are not in data.sql because H2's CURRENT_DATE uses
 * the JVM default zone, while coupon validation uses the application {@link Clock}. Near midnight the two can
 * disagree on the date.
 */
@Component
public class CouponSeeder implements ApplicationRunner {

    private final Clock clock;
    private final CouponRepository couponRepository;

    public CouponSeeder(Clock clock, CouponRepository couponRepository) {
        this.clock = clock;
        this.couponRepository = couponRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now(clock);
        seed("LASTDAY15", 15, today);
        seed("EXPIRED20", 20, today.minusDays(1));
    }

    private void seed(String code, int percentOff, LocalDate expiresAt) {
        if (couponRepository.findByCode(code).isEmpty()) {
            couponRepository.save(new Coupon(code, percentOff, expiresAt));
        }
    }
}
