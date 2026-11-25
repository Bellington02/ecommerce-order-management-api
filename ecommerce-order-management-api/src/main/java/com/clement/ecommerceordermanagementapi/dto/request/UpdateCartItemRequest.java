package com.clement.ecommerceordermanagementapi.dto.request;

import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data

public class UpdateCartItemRequest {

    @Positive(message = "Quantity must be at least 1")
    private Integer quantity;

}