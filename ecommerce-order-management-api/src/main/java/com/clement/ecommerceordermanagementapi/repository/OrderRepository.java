package com.clement.ecommerceordermanagementapi.repository;

import com.clement.ecommerceordermanagementapi.entity.Order;
import com.clement.ecommerceordermanagementapi.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    Page<Order> findByUser(User user, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUser(Long id, User user);

    @EntityGraph(attributePaths = "items")
    @Override
    Page<Order> findAll(Pageable pageable);
}