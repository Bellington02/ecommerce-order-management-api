package com.clement.ecommerceordermanagementapi.repository;

import com.clement.ecommerceordermanagementapi.entity.Cart;
import com.clement.ecommerceordermanagementapi.entity.CartItem;
import com.clement.ecommerceordermanagementapi.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    boolean existsByProductId(Long productId);

    Optional<CartItem> findByCartAndProduct(Cart cart, Product product);
}