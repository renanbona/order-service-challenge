package com.acme.orders.service;

import com.acme.orders.domain.Coupon;
import com.acme.orders.domain.Order;
import com.acme.orders.domain.OrderItem;
import com.acme.orders.domain.OrderStatus;
import com.acme.orders.domain.Product;
import com.acme.orders.repository.CouponRepository;
import com.acme.orders.repository.OrderRepository;
import com.acme.orders.repository.ProductRepository;
import com.acme.orders.web.dto.CreateOrderRequest;
import com.acme.orders.web.dto.OrderItemRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CouponRepository couponRepository;
    private final PricingService pricingService;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        CouponRepository couponRepository,
                        PricingService pricingService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.couponRepository = couponRepository;
        this.pricingService = pricingService;
    }

    @Transactional
    public Order create(CreateOrderRequest request) {
        Order order = new Order(request.customerId());
        Map<Long, Product> products = lockProducts(request.items());

        for (OrderItemRequest itemRequest : request.items()) {
            Product product = products.get(itemRequest.productId());

            if (product.getStock() < itemRequest.quantity()) {
                throw new BusinessException("Insufficient stock for product " + product.getSku());
            }
            product.setStock(product.getStock() - itemRequest.quantity());

            order.addItem(new OrderItem(product, itemRequest.quantity()));
        }

        if (request.couponCode() != null && !request.couponCode().isBlank()) {
            Coupon coupon = couponRepository.findByCode(request.couponCode())
                    .orElseThrow(() -> new NotFoundException("Coupon not found: " + request.couponCode()));
            pricingService.validate(coupon);
            order.setCoupon(coupon);
            order.setDiscount(pricingService.discountFor(order.subtotal(), coupon));
        }

        Order saved = orderRepository.save(order);
        log.info("Order {} created for customer {}", saved.getId(), saved.getCustomerId());
        return saved;
    }

    /**
     * Loads and row-locks every product in the order, so concurrent orders check and decrement stock one at a time.
     * Products are locked in ascending id order to avoid deadlocks between orders containing the same products.
     */
    private Map<Long, Product> lockProducts(List<OrderItemRequest> items) {
        Map<Long, Product> products = new HashMap<>();
        items.stream()
                .map(OrderItemRequest::productId)
                .distinct()
                .sorted()
                .forEach(id -> products.put(id, productRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new NotFoundException("Product not found: " + id))));
        return products;
    }

    public Order get(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    public List<Order> listByCustomer(Long customerId) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public Order cancel(Long id) {
        Order order = get(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException("Order " + id + " is already cancelled");
        }

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        restoreStock(order);

        log.info("Order {} cancelled", id);
        return order;
    }

    @Transactional
    public void restoreStock(Order order) {
        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStock(product.getStock() + item.getQuantity());
        }
    }
}
