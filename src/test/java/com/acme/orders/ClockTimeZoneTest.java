package com.acme.orders;

import com.acme.orders.repository.CouponRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pins the clock to 23:30 in São Paulo, when UTC is already on the next day, to prove that order timestamps and
 * seeded coupon dates come from the application clock and not from the JVM or the database zone.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:orders-clock;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ClockTimeZoneTest {

    // 2026-03-09T23:30 in America/Sao_Paulo (UTC-3), already 2026-03-10 in UTC.
    static final Instant NOW = Instant.parse("2026-03-10T02:30:00Z");

    @TestBean(name = "clock")
    Clock clock;

    static Clock clock() {
        return Clock.fixed(NOW, ZoneId.of("America/Sao_Paulo"));
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    CouponRepository couponRepository;

    @Test
    void createdAtComesFromInjectedClock() throws Exception {
        String location = mvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 1, "items": [ { "productId": 2, "quantity": 1 } ] }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").value("2026-03-10T02:30:00Z"))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdAt").value("2026-03-10T02:30:00Z"));
    }

    @Test
    void seedDatesUseClockZoneNotJvmZone() {
        assertEquals(LocalDate.of(2026, 3, 9), couponRepository.findByCode("LASTDAY15").orElseThrow().getExpiresAt());
        assertEquals(LocalDate.of(2026, 3, 8), couponRepository.findByCode("EXPIRED20").orElseThrow().getExpiresAt());
    }

    @Test
    void expiredCouponRejectedNearMidnight() throws Exception {
        mvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 1, "items": [ { "productId": 2, "quantity": 1 } ], "couponCode": "EXPIRED20" }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Coupon EXPIRED20 is expired"));
    }
}
