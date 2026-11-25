package com.clement.ecommerceordermanagementapi.exception;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String productName, int available, int requested) {
        super(String.format(

                "Insufficient stock for '%s': requested %d, only %d available",
                productName, requested, available));
    }
}