package com.acme.orders.service;

import com.acme.orders.domain.Product;
import com.acme.orders.repository.ProductRepository;
import com.acme.orders.web.dto.CreateOrderRequest;
import com.acme.orders.web.dto.OrderItemRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ConcurrentOrderTest {

    private static final int THREADS = 10;

    @Autowired
    OrderService orderService;

    @Autowired
    ProductRepository productRepository;

    @Test
    void concurrentOrdersNeverSellMoreThanTheStock() throws Exception {
        Product product = newProduct(5);

        List<Outcome> outcomes = runConcurrently(THREADS, i -> List.of(new OrderItemRequest(product.getId(), 1)));

        assertThat(outcomes).filteredOn(o -> o == Outcome.CREATED).hasSize(5);
        assertThat(outcomes).filteredOn(o -> o == Outcome.INSUFFICIENT_STOCK).hasSize(5);
        assertThat(stockOf(product)).isZero();
    }

    @Test
    void concurrentOrdersWithProductsInReverseOrderDoNotDeadlock() throws Exception {
        Product a = newProduct(THREADS);
        Product b = newProduct(THREADS);

        List<Outcome> outcomes = runConcurrently(THREADS, i -> i % 2 == 0
                ? List.of(new OrderItemRequest(a.getId(), 1), new OrderItemRequest(b.getId(), 1))
                : List.of(new OrderItemRequest(b.getId(), 1), new OrderItemRequest(a.getId(), 1)));

        assertThat(outcomes).containsOnly(Outcome.CREATED);
        assertThat(stockOf(a)).isZero();
        assertThat(stockOf(b)).isZero();
    }

    private enum Outcome { CREATED, INSUFFICIENT_STOCK }

    private interface ItemsForThread {
        List<OrderItemRequest> items(int threadIndex);
    }

    /** Starts all orders at the same moment and returns how each one ended; any other exception fails the test. */
    private List<Outcome> runConcurrently(int threads, ItemsForThread itemsForThread) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Outcome>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                CreateOrderRequest request = new CreateOrderRequest(100L + i, itemsForThread.items(i), null);
                Callable<Outcome> task = () -> {
                    start.await();
                    try {
                        orderService.create(request);
                        return Outcome.CREATED;
                    } catch (BusinessException e) {
                        assertThat(e).hasMessageContaining("Insufficient stock");
                        return Outcome.INSUFFICIENT_STOCK;
                    }
                };
                futures.add(executor.submit(task));
            }
            start.countDown();

            List<Outcome> outcomes = new ArrayList<>();
            for (Future<Outcome> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            executor.shutdownNow();
        }
    }

    private Product newProduct(int stock) {
        String sku = "CONC-" + UUID.randomUUID();
        return productRepository.save(new Product(sku, "Concurrency test product", new BigDecimal("10.00"), stock));
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }
}
