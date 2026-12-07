package com.acme.orders.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderTest {

    @Test
    void usesTheCreationTimeItIsGiven() {
        Instant createdAt = Instant.parse("2026-03-10T02:30:00Z");

        Order order = new Order(42L, createdAt);

        assertEquals(createdAt, order.getCreatedAt());
        assertEquals(42L, order.getCustomerId());
        assertEquals(OrderStatus.CREATED, order.getStatus());
    }
}
