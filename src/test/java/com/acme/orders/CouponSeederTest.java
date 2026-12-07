package com.acme.orders;

import com.acme.orders.domain.Coupon;
import com.acme.orders.repository.CouponRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CouponSeederTest {

    // 23:30 on 2026-03-09 in São Paulo, already 2026-03-10 in UTC.
    static final Instant NEAR_MIDNIGHT = Instant.parse("2026-03-10T02:30:00Z");

    final CouponRepository repository = mock(CouponRepository.class);

    @Test
    void seedsDatesInTheClockZone() {
        Map<String, LocalDate> seeded = seedWith(ZoneId.of("America/Sao_Paulo"));

        assertEquals(LocalDate.of(2026, 3, 9), seeded.get("LASTDAY15"));
        assertEquals(LocalDate.of(2026, 3, 8), seeded.get("EXPIRED20"));
    }

    @Test
    void sameInstantInAnotherZoneGivesAnotherDay() {
        Map<String, LocalDate> seeded = seedWith(ZoneId.of("UTC"));

        assertEquals(LocalDate.of(2026, 3, 10), seeded.get("LASTDAY15"));
        assertEquals(LocalDate.of(2026, 3, 9), seeded.get("EXPIRED20"));
    }

    @Test
    void skipsCouponsThatAlreadyExist() {
        when(repository.findByCode(anyString()))
                .thenReturn(Optional.of(new Coupon("X", 1, LocalDate.of(2099, 1, 1))));

        seeder(ZoneId.of("America/Sao_Paulo")).run(null);

        verify(repository, never()).save(any());
    }

    private Map<String, LocalDate> seedWith(ZoneId zone) {
        when(repository.findByCode(anyString())).thenReturn(Optional.empty());

        seeder(zone).run(null);

        ArgumentCaptor<Coupon> saved = ArgumentCaptor.forClass(Coupon.class);
        verify(repository, times(2)).save(saved.capture());
        List<Coupon> coupons = saved.getAllValues();
        return coupons.stream().collect(Collectors.toMap(Coupon::getCode, Coupon::getExpiresAt));
    }

    private CouponSeeder seeder(ZoneId zone) {
        return new CouponSeeder(Clock.fixed(NEAR_MIDNIGHT, zone), repository);
    }
}
