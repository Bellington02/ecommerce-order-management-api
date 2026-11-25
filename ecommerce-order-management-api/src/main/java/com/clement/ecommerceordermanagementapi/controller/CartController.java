package com.clement.ecommerceordermanagementapi.controller;
import com.clement.ecommerceordermanagementapi.dto.request.AddCartItemRequest;
import com.clement.ecommerceordermanagementapi.dto.request.UpdateCartItemRequest;
import com.clement.ecommerceordermanagementapi.dto.response.CartResponse;
import com.clement.ecommerceordermanagementapi.entity.User;
import com.clement.ecommerceordermanagementapi.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor

public class CartController {
    private final CartService cartService;
    @Operation(summary = "Get the authenticated user's cart")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cart retrieved"),
            @ApiResponse(responseCode = "404", description = "Cart not found for this user")
    })
    @GetMapping
    public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(cartService.getCart(currentUser));
    }

    @Operation(summary = "Add a product to the cart",
            description = "If the product is already in the cart, increments its quantity instead of duplicating the line item.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item added/updated in cart"),
            @ApiResponse(responseCode = "404", description = "Product not found"),
            @ApiResponse(responseCode = "409", description = "Insufficient stock, or product is unavailable")
    })
    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody AddCartItemRequest request) {

        return ResponseEntity.ok(cartService.addItem(currentUser, request));
    }

    @Operation(summary = "Set a cart item's quantity directly")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Quantity updated"),
            @ApiResponse(responseCode = "404", description = "Cart item not found"),
            @ApiResponse(responseCode = "409", description = "Requested quantity exceeds available stock")
    })
    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateItemQuantity(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateCartItemRequest request) {

        return ResponseEntity.ok(cartService.updateItemQuantity(currentUser, itemId, request));
    }

    @Operation(summary = "Remove an item from the cart")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item removed"),
            @ApiResponse(responseCode = "404", description = "Cart item not found")
    })
    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> removeItem(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long itemId) {

        return ResponseEntity.ok(cartService.removeItem(currentUser, itemId));
    }

    @Operation(summary = "Remove all items from the cart")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cart cleared")
    })
    @DeleteMapping
    public ResponseEntity<CartResponse> clearCart(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(cartService.clearCart(currentUser));
    }
}
