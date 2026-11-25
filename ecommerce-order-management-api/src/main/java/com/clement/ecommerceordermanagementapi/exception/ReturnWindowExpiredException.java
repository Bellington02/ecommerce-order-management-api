package com.clement.ecommerceordermanagementapi.exception;

public class ReturnWindowExpiredException extends RuntimeException {

    public ReturnWindowExpiredException() {

        super("Return window has expired — returns are only allowed within 15 days of delivery");
    }
}
