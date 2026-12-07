package com.acme.orders.service;

import com.acme.orders.domain.Order;
import com.acme.orders.domain.Product;
import com.acme.orders.repository.CouponRepository;
import com.acme.orders.repository.OrderRepository;
import com.acme.orders.repository.ProductRepository;
import com.acme.orders.web.dto.CreateOrderRequest;
import com.acme.orders.web.dto.OrderItemRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderServiceClockTest {

    @Test
    void createStampsTheOrderWithTheInjectedClock() {
        Instant now = Instant.parse("2026-03-10T02:30:00Z");
        Clock clock = Clock.fixed(now, ZoneId.of("America/Sao_Paulo"));

        OrderRepository orders = mock(OrderRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        when(products.findById(2L))
                .thenReturn(Optional.of(new Product("MS-002", "Wireless Mouse", new BigDecimal("150.00"), 50)));
        when(orders.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderService service = new OrderService(orders, products, mock(CouponRepository.class),
                new PricingService(clock), clock);

        Order order = service.create(new CreateOrderRequest(1L, List.of(new OrderItemRequest(2L, 1)), null));

        assertEquals(now, order.getCreatedAt());
    }
}
