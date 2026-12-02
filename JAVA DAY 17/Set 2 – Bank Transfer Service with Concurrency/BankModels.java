package com.hexaware.day17.set2;

import java.math.BigDecimal;

public record Account(
        long accountId,
        String holderName,
        BigDecimal balance
) {}

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String message) {
        super(message);
    }
}

public class TransferFailedException extends RuntimeException {
    public TransferFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
