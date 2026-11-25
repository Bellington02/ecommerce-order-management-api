package com.clement.ecommerceordermanagementapi.repository;

import com.clement.ecommerceordermanagementapi.entity.Cart;
import com.clement.ecommerceordermanagementapi.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartRepository

        extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUser(User user);
}
