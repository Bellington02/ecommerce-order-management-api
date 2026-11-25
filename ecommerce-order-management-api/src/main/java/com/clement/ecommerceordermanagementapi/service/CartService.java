package com.clement.ecommerceordermanagementapi.service;
import com.clement.ecommerceordermanagementapi.dto.request.AddCartItemRequest;
import com.clement.ecommerceordermanagementapi.dto.request.UpdateCartItemRequest;
import com.clement.ecommerceordermanagementapi.dto.response.CartItemResponse;
import com.clement.ecommerceordermanagementapi.dto.response.CartResponse;
import com.clement.ecommerceordermanagementapi.entity.*;
import com.clement.ecommerceordermanagementapi.exception.InsufficientStockException;
import com.clement.ecommerceordermanagementapi.exception.ProductUnavailableException;
import com.clement.ecommerceordermanagementapi.exception.ResourceNotFoundException;
import com.clement.ecommerceordermanagementapi.repository.CartItemRepository;
import com.clement.ecommerceordermanagementapi.repository.CartRepository;
import com.clement.ecommerceordermanagementapi.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j

public class CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;

    public CartResponse getCart(User currentUser) {
        Cart cart = getCartForUser(currentUser);
        return mapToResponse(cart);
    }

    public CartResponse addItem(User currentUser, AddCartItemRequest request) {
        Cart cart = getCartForUser(currentUser);

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.getProductId()));

        CartItem existingItem = cartItemRepository.findByCartAndProduct(cart, product).orElse(null);

        int requestedTotal = request.getQuantity() + (existingItem != null ? existingItem.getQuantity() : 0);

        if (product.getStatus() != ProductStatus.ACTIVE) {
            throw new ProductUnavailableException(product.getName());
        }

        if (requestedTotal > product.getStockQuantity()) {
            throw new InsufficientStockException(product.getName(), product.getStockQuantity(), requestedTotal);
        }

        if (existingItem != null) {
            existingItem.setQuantity(existingItem.getQuantity() + request.getQuantity());
            cartItemRepository.save(existingItem);
        } else {
            CartItem newItem = CartItem.builder()
                    .cart(cart)
                    .product(product)
                    .quantity(request.getQuantity())
                    .build();
            cartItemRepository.save(newItem);
        }

        log.info("Item added to cart for user: {}", currentUser.getActualUsername());
        return mapToResponse(getCartForUser(currentUser));
    }

    public CartResponse updateItemQuantity(User currentUser, Long itemId, UpdateCartItemRequest request) {
        Cart cart = getCartForUser(currentUser);
        CartItem item = findItemInCart(cart, itemId);


        if (request.getQuantity() > item.getProduct().getStockQuantity()) {
            throw new InsufficientStockException(
                    item.getProduct().getName(), item.getProduct().getStockQuantity(), request.getQuantity());
        }

        item.setQuantity(request.getQuantity());
        cartItemRepository.save(item);

        return mapToResponse(getCartForUser(currentUser));
    }

    public CartResponse removeItem(User currentUser, Long itemId) {
        Cart cart = getCartForUser(currentUser);
        CartItem item = findItemInCart(cart, itemId);

        cart.getItems().remove(item);
        cartItemRepository.delete(item);

        return mapToResponse(getCartForUser(currentUser));
    }

    public CartResponse clearCart(User currentUser) {
        Cart cart = getCartForUser(currentUser);
        cartItemRepository.deleteAll(cart.getItems());
        cart.getItems().clear();

        return mapToResponse(cart);
    }

    private Cart getCartForUser(User user) {
        return cartRepository.findByUser(user)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "user", user.getEmail()));
    }

    private CartItem findItemInCart(Cart cart, Long itemId) {
        return cart.getItems().stream()
                .filter(item -> item.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("CartItem", itemId));
    }

    private CartResponse mapToResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cart.getItems().stream()
                .map(item -> {
                    Product product = item.getProduct();
                    boolean available = product.getStatus() == ProductStatus.ACTIVE
                            && product.getStockQuantity() >= item.getQuantity();

                    BigDecimal subtotal = product.getPrice()
                            .multiply(BigDecimal.valueOf(item.getQuantity()));

                    return CartItemResponse.builder()
                            .id(item.getId())
                            .productId(product.getId())
                            .productName(product.getName())
                            .price(product.getPrice())
                            .quantity(item.getQuantity())
                            .subtotal(subtotal)
                            .available(available)
                            .build();
                })
                .collect(Collectors.toList());

        BigDecimal total = itemResponses.stream()
                .map(CartItemResponse::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return CartResponse.builder()
                .id(cart.getId())
                .items(itemResponses)
                .totalAmount(total)
                .build();
    }
}
