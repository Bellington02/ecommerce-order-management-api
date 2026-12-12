package com.clement.ecommerceordermanagementapi.service;

import com.clement.ecommerceordermanagementapi.dto.request.CategoryRequest;
import com.clement.ecommerceordermanagementapi.dto.response.CategoryResponse;
import com.clement.ecommerceordermanagementapi.entity.Category;
import com.clement.ecommerceordermanagementapi.exception.DuplicateResourceException;
import com.clement.ecommerceordermanagementapi.exception.ResourceInUseException;
import com.clement.ecommerceordermanagementapi.exception.ResourceNotFoundException;
import com.clement.ecommerceordermanagementapi.repository.CartItemRepository;
import com.clement.ecommerceordermanagementapi.repository.CategoryRepository;
import com.clement.ecommerceordermanagementapi.repository.OrderItemRepository;
import com.clement.ecommerceordermanagementapi.repository.ProductRepository;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j

public class CategoryService {
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;


    public CategoryResponse createCategory(CategoryRequest request) {
        log.info("Creating new category with name: {}", request.getName());

        if (categoryRepository.existsByName(request.getName())) {
            throw new DuplicateResourceException("Category", "name", request.getName());
        }

        Category category = Category.builder()
                .name(request.getName())
                .description(request.getDescription())
                .build();

        Category saved = categoryRepository.save(category);
        log.info("Category created successfully with ID: {}", saved.getId());

        return mapToResponse(saved);
    }

    public CategoryResponse getCategoryById(Long id) {
        log.info("Fetching category with ID: {}", id);

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));

        return mapToResponse(category);
    }

    public List<CategoryResponse> getAllCategories() {
        log.info("Fetching all categories");

        return categoryRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        log.info("Updating category with ID: {}", id);

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));

        if (!category.getName().equals(request.getName())
                && categoryRepository.existsByName(request.getName())) {
            throw new DuplicateResourceException("Category", "name", request.getName());
        }

        category.setName(request.getName());
        category.setDescription(request.getDescription());

        Category updated = categoryRepository.save(category);
        log.info("Category updated successfully with ID: {}", updated.getId());

        return mapToResponse(updated);
    }

    public void deleteCategory(Long id) {
        log.info("Deleting category with ID: {}", id);

        if (!categoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Category", id);
        }

        if (productRepository.existsByCategoryId(id)) {
            throw new ResourceInUseException(
                    "Category cannot be deleted because it still has products. Move or delete those products first.");
        }
        categoryRepository.deleteById(id);
        log.info("Category deleted successfully with ID: {}", id);
    }

    private CategoryResponse mapToResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .description(category.getDescription())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }
}
