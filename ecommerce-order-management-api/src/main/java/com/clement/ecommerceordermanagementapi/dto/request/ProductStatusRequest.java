package com.clement.ecommerceordermanagementapi.dto.request;

import com.clement.ecommerceordermanagementapi.entity.ProductStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProductStatusRequest {

    @NotNull(message = "Status is required")
    private ProductStatus status;
}