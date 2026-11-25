package com.clement.ecommerceordermanagementapi.exception;

public class InvalidOrderStateException extends RuntimeException {

    public InvalidOrderStateException(String currentStatus, String attemptedStatus) {
        super(String.format(
                "Cannot transition order from %s to %s", currentStatus, attemptedStatus));
    }
}
