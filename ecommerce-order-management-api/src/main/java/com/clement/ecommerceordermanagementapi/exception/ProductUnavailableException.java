package com.clement.ecommerceordermanagementapi.exception;

public class ProductUnavailableException extends RuntimeException {

    public ProductUnavailableException(String productName) {
        super(String.format("'%s' is currently unavailable", productName));
    }
}
