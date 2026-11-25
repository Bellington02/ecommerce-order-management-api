package com.clement.ecommerceordermanagementapi.controller;

import com.clement.ecommerceordermanagementapi.dto.request.OrderStatusRequest;
import com.clement.ecommerceordermanagementapi.dto.response.OrderResponse;
import com.clement.ecommerceordermanagementapi.dto.response.PageResponse;
import com.clement.ecommerceordermanagementapi.entity.User;
import com.clement.ecommerceordermanagementapi.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor

public class OrderController {

    private final OrderService orderService;
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@AuthenticationPrincipal User currentUser) {
        OrderResponse response = orderService.createOrder(currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Transition an order's status (Admin only)",
            description = "Validates the transition against the allowed order status lifecycle.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Invalid status transition")
    })
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderStatusRequest request) {

        OrderResponse response = orderService.updateOrderStatus(id, request.getStatus());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Request a return for a delivered order",
            description = "Only allowed within 15 days of delivery. Requires admin approval to finalize.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Return requested"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Order not eligible for return, or return window expired")
    })
    @PatchMapping("/{id}/return-request")
    public ResponseEntity<OrderResponse> requestReturn(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id) {

        OrderResponse response = orderService.requestReturn(currentUser, id);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Cancel an order",
            description = "Allowed only while the order is PENDING, CONFIRMED, or PROCESSING. Restores deducted stock.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order cancelled"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Order cannot be cancelled in its current status")
    })
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id) {

        OrderResponse response = orderService.cancelOrder(currentUser, id);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get the authenticated customer's order history")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orders retrieved")
    })
    @GetMapping
    public ResponseEntity<PageResponse<OrderResponse>> getMyOrders(
            @AuthenticationPrincipal User currentUser,
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(orderService.getMyOrders(currentUser, pageable));
    }

    @Operation(summary = "Get a single order belonging to the authenticated customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getMyOrderById(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id) {

        return ResponseEntity.ok(orderService.getMyOrderById(currentUser, id));
    }

    @Operation(summary = "List all orders across all customers (Admin only)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orders retrieved")
    })
    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PageResponse<OrderResponse>> getAllOrders(
          @ParameterObject  @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(orderService.getAllOrders(pageable));
    }

}
