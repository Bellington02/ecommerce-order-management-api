package com.clement.ecommerceordermanagementapi.service;

import com.clement.ecommerceordermanagementapi.dto.request.ProductRequest;
import com.clement.ecommerceordermanagementapi.dto.response.CategoryResponse;
import com.clement.ecommerceordermanagementapi.dto.response.PageResponse;
import com.clement.ecommerceordermanagementapi.dto.response.ProductResponse;
import com.clement.ecommerceordermanagementapi.entity.Category;
import com.clement.ecommerceordermanagementapi.entity.Product;
import com.clement.ecommerceordermanagementapi.entity.ProductStatus;
import com.clement.ecommerceordermanagementapi.exception.DuplicateResourceException;
import com.clement.ecommerceordermanagementapi.exception.ResourceInUseException;
import com.clement.ecommerceordermanagementapi.exception.ResourceNotFoundException;
import com.clement.ecommerceordermanagementapi.repository.CartItemRepository;
import com.clement.ecommerceordermanagementapi.repository.CategoryRepository;
import com.clement.ecommerceordermanagementapi.repository.OrderItemRepository;
import com.clement.ecommerceordermanagementapi.repository.ProductRepository;
import com.clement.ecommerceordermanagementapi.specification.ProductSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final CartItemRepository cartItemRepository;
    private final OrderItemRepository orderItemRepository;

    public ProductResponse createProduct(ProductRequest request) {
        log.info("Creating new product with SKU: {}", request.getSku());

        if (productRepository.existsBySku(request.getSku())) {
            throw new DuplicateResourceException("Product", "sku", request.getSku());
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", request.getCategoryId()));

        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .sku(request.getSku())
                .stockQuantity(request.getStockQuantity())
                .status(ProductStatus.ACTIVE)
                .category(category)
                .build();

        Product saved = productRepository.save(product);
        log.info("Product created successfully with ID: {}", saved.getId());

        return mapToResponse(saved);
    }

    public ProductResponse getProductById(Long id) {
        log.info("Fetching product with ID: {}", id);

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        return mapToResponse(product);
    }

    public List<ProductResponse> getAllProducts() {
        log.info("Fetching all products");

        return productRepository.findAllWithCategory()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public ProductResponse updateProduct(Long id, ProductRequest request) {
        log.info("Updating product with ID: {}", id);

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        if (!product.getSku().equals(request.getSku())
                && productRepository.existsBySku(request.getSku())) {
            throw new DuplicateResourceException("Product", "sku", request.getSku());
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", request.getCategoryId()));

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setSku(request.getSku());
        product.setStockQuantity(request.getStockQuantity());
        product.setCategory(category);

        Product updated = productRepository.save(product);
        log.info("Product updated successfully with ID: {}", updated.getId());

        return mapToResponse(updated);
    }
    public ProductResponse updateProductStatus(Long id, ProductStatus status) {
        log.info("Updating status for product ID: {} to {}", id, status);

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        product.setStatus(status);
        Product updated = productRepository.save(product);

        log.info("Product status updated successfully for ID: {}", id);
        return mapToResponse(updated);
    }

    public void deleteProduct(Long id) {
        log.info("Deleting product with ID: {}", id);

        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Product", id);
        }

        if (orderItemRepository.existsByProductId(id) || cartItemRepository.existsByProductId(id)) {
            throw new ResourceInUseException(
                    "Product cannot be deleted because it appears in orders or carts. Set its status to DISCONTINUED instead.");
        }

        productRepository.deleteById(id);
        log.info("Product deleted successfully with ID: {}", id);
    }

    private ProductResponse mapToResponse(Product product) {return ProductResponse.builder()
            .id(product.getId())
            .name(product.getName())
            .description(product.getDescription())
            .price(product.getPrice())
            .sku(product.getSku())
            .stockQuantity(product.getStockQuantity())
            .status(product.getStatus().name())
            .category(CategoryResponse.builder()
                    .id(product.getCategory().getId())
                    .name(product.getCategory().getName())
                    .description(product.getCategory().getDescription())
                    .createdAt(product.getCategory().getCreatedAt())
                    .updatedAt(product.getCategory().getUpdatedAt())
                    .build())
            .createdAt(product.getCreatedAt())
            .updatedAt(product.getUpdatedAt())
            .build();
    }
    public PageResponse<ProductResponse> searchProducts(
            String search, Long categoryId,
            BigDecimal minPrice, BigDecimal maxPrice, ProductStatus status, Pageable pageable) {

        log.info("Searching products with filters");

        Specification<Product> spec = Specification
                .where(ProductSpecification.hasName(search))
                .and(ProductSpecification.hasCategory(categoryId))
                .and(ProductSpecification.priceGreaterThanOrEqual(minPrice))
                .and(ProductSpecification.priceLessThanOrEqual(maxPrice))
                .and(ProductSpecification.hasStatus(status));

        Page<Product> productPage = productRepository.findAll(spec, pageable);

        List<ProductResponse> products = productPage.getContent()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return PageResponse.<ProductResponse>builder()
                .content(products)
                .pageNumber(productPage.getNumber())
                .pageSize(productPage.getSize())
                .totalElements(productPage.getTotalElements())
                .totalPages(productPage.getTotalPages())
                .firstPage(productPage.isFirst())
                .lastPage(productPage.isLast())
                .hasNext(productPage.hasNext())
                .hasPrevious(productPage.hasPrevious())
                .build();
    }
}
