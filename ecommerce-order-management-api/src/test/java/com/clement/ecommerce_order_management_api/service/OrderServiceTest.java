package com.clement.ecommerce_order_management_api.service;

import com.clement.ecommerceordermanagementapi.entity.*;
import com.clement.ecommerceordermanagementapi.exception.EmptyCartException;
import com.clement.ecommerceordermanagementapi.exception.InsufficientStockException;
import com.clement.ecommerceordermanagementapi.exception.ProductUnavailableException;
import com.clement.ecommerceordermanagementapi.repository.CartRepository;
import com.clement.ecommerceordermanagementapi.repository.OrderRepository;
import com.clement.ecommerceordermanagementapi.dto.response.OrderResponse;
import com.clement.ecommerceordermanagementapi.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    @InjectMocks
    private OrderService orderService;

    private User testUser;
    private Cart testCart;
    private Product testProduct;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .email("test@example.com")
                .username("testuser")
                .role(Role.CUSTOMER)
                .build();

        testProduct = Product.builder()
                .id(1L)
                .name("Laptop")
                .price(new BigDecimal("1000.00"))
                .stockQuantity(10)
                .status(ProductStatus.ACTIVE)
                .build();

        CartItem cartItem = CartItem.builder()
                .product(testProduct)
                .quantity(2)
                .build();

        testCart = Cart.builder()
                .id(1L)
                .user(testUser)
                .items(new ArrayList<>(List.of(cartItem)))
                .build();
    }

    @Test
    void createOrder_withEmptyCart_throwsEmptyCartException() {
        testCart.setItems(new ArrayList<>());
        when(cartRepository.findByUser(testUser)).thenReturn(Optional.of(testCart));

        assertThrows(EmptyCartException.class, () -> orderService.createOrder(testUser));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_withValidCart_calculatesCorrectTotal() {
        when(cartRepository.findByUser(testUser)).thenReturn(Optional.of(testCart));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(1L);
            order.setOrderReference("test-ref");
            return order;
        });

        OrderResponse response = orderService.createOrder(testUser);

        assertEquals(new BigDecimal("2000.00"), response.getTotalAmount());
        assertEquals(8, testProduct.getStockQuantity());
    }

    @Test
    void createOrder_withInsufficientStock_throwsInsufficientStockException() {
        testProduct.setStockQuantity(1);
        when(cartRepository.findByUser(testUser)).thenReturn(Optional.of(testCart));

        assertThrows(InsufficientStockException.class, () -> orderService.createOrder(testUser));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_withDiscontinuedProduct_throwsProductUnavailableException() {
        testProduct.setStatus(ProductStatus.DISCONTINUED);
        when(cartRepository.findByUser(testUser)).thenReturn(Optional.of(testCart));

        assertThrows(ProductUnavailableException.class, () -> orderService.createOrder(testUser));

        verify(orderRepository, never()).save(any());
    }
}