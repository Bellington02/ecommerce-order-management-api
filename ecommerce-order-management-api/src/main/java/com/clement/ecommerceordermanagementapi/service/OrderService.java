package com.clement.ecommerceordermanagementapi.service;

import com.clement.ecommerceordermanagementapi.dto.request.ProductRequest;
import com.clement.ecommerceordermanagementapi.dto.response.*;
import com.clement.ecommerceordermanagementapi.entity.*;
import com.clement.ecommerceordermanagementapi.exception.*;
import com.clement.ecommerceordermanagementapi.repository.CartRepository;
import com.clement.ecommerceordermanagementapi.repository.CategoryRepository;
import com.clement.ecommerceordermanagementapi.repository.OrderRepository;
import com.clement.ecommerceordermanagementapi.repository.ProductRepository;
import com.clement.ecommerceordermanagementapi.specification.ProductSpecification;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;

    @Transactional
    public OrderResponse createOrder(User currentUser) {
        log.info("Creating order for user: {}", currentUser.getActualUsername());

        Cart cart = cartRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "user", currentUser.getEmail()));

        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException();
        }

        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();

            if (product.getStatus() != ProductStatus.ACTIVE) {
                throw new ProductUnavailableException(product.getName());
            }

            if (cartItem.getQuantity() > product.getStockQuantity()) {
                throw new InsufficientStockException(
                        product.getName(), product.getStockQuantity(), cartItem.getQuantity());
            }

            product.setStockQuantity(product.getStockQuantity() - cartItem.getQuantity());

            BigDecimal subtotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()));

            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(cartItem.getQuantity())
                    .unitPrice(product.getPrice())
                    .subtotal(subtotal)
                    .build();

            orderItems.add(orderItem);
            total = total.add(subtotal);
        }

        Order order = Order.builder()
                .user(currentUser)
                .status(OrderStatus.PENDING)
                .totalAmount(total)
                .build();

        orderItems.forEach(item -> item.setOrder(order));
        order.setItems(orderItems);

        Order savedOrder = orderRepository.save(order);

        cart.getItems().clear();
        cartRepository.save(cart);

        log.info("Order created successfully: {}", savedOrder.getOrderReference());
        return mapToResponse(savedOrder);
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (!OrderStatusTransition.isValidTransition(order.getStatus(), newStatus)) {
            throw new InvalidOrderStateException(order.getStatus().name(), newStatus.name());
        }

        order.setStatus(newStatus);

        if (newStatus == OrderStatus.DELIVERED) {
            order.setDeliveredAt(LocalDateTime.now());
        }

        Order updated = orderRepository.save(order);
        log.info("Order {} transitioned to {}", order.getOrderReference(), newStatus);

        return mapToResponse(updated);
    }

    @Transactional
    public OrderResponse requestReturn(User currentUser, Long orderId) {
        Order order = orderRepository.findByIdAndUser(orderId, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (!OrderStatusTransition.isValidTransition(order.getStatus(), OrderStatus.RETURN_REQUESTED)) {
            throw new InvalidOrderStateException(order.getStatus().name(), OrderStatus.RETURN_REQUESTED.name());
        }

        if (order.getDeliveredAt().plusDays(15).isBefore(LocalDateTime.now())) {
            throw new ReturnWindowExpiredException();
        }

        order.setStatus(OrderStatus.RETURN_REQUESTED);
        Order updated = orderRepository.save(order);

        log.info("Return requested for order {} by user: {}",
                order.getOrderReference(), currentUser.getActualUsername());
        return mapToResponse(updated);
    }

    @Transactional
    public OrderResponse cancelOrder(User currentUser, Long orderId) {
        Order order = orderRepository.findByIdAndUser(orderId, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (!OrderStatusTransition.isValidTransition(order.getStatus(), OrderStatus.CANCELLED)) {
            throw new InvalidOrderStateException(order.getStatus().name(), OrderStatus.CANCELLED.name());
        }

        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
        }

        order.setStatus(OrderStatus.CANCELLED);
        Order updated = orderRepository.save(order);

        log.info("Order {} cancelled by user: {}", order.getOrderReference(), currentUser.getActualUsername());
        return mapToResponse(updated);
    }
    public PageResponse<OrderResponse> getAllOrders(Pageable pageable) {
        Page<Order> orderPage = orderRepository.findAll(pageable);

        List<OrderResponse> orders = orderPage.getContent()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return PageResponse.<OrderResponse>builder()
                .content(orders)
                .pageNumber(orderPage.getNumber())
                .pageSize(orderPage.getSize())
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .firstPage(orderPage.isFirst())
                .lastPage(orderPage.isLast())
                .hasNext(orderPage.hasNext())
                .hasPrevious(orderPage.hasPrevious())
                .build();
    }

    public PageResponse<OrderResponse> getMyOrders(User currentUser, Pageable pageable) {
        log.info("Fetching orders for user: {}", currentUser.getActualUsername());

        Page<Order> orderPage = orderRepository.findByUser(currentUser, pageable);

        List<OrderResponse> orders = orderPage.getContent()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return PageResponse.<OrderResponse>builder()
                .content(orders)
                .pageNumber(orderPage.getNumber())
                .pageSize(orderPage.getSize())
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .firstPage(orderPage.isFirst())
                .lastPage(orderPage.isLast())
                .hasNext(orderPage.hasNext())
                .hasPrevious(orderPage.hasPrevious())
                .build();
    }

    public OrderResponse getMyOrderById(User currentUser, Long orderId) {
        Order order = orderRepository.findByIdAndUser(orderId, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        return mapToResponse(order);
    }

    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> OrderItemResponse.builder()
                        .productId(item.getProduct().getId())
                        .productName(item.getProduct().getName())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .subtotal(item.getSubtotal())
                        .build())
                .collect(Collectors.toList());

        return OrderResponse.builder()
                .id(order.getId())
                .orderReference(order.getOrderReference())
                .status(order.getStatus().name())
                .items(itemResponses)
                .totalAmount(order.getTotalAmount())
                .deliveredAt(order.getDeliveredAt())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }
}
