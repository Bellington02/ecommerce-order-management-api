package com.clement.ecommerceordermanagementapi.dto.request;

import com.clement.ecommerceordermanagementapi.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OrderStatusRequest {

    @NotNull(message = "Status is required")
    private OrderStatus status;
}
