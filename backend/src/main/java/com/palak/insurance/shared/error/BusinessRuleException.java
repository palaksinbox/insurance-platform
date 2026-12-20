package com.palak.insurance.shared.error;

/** Base type for every broken insurance rule. Mapped to HTTP 409 (or 422 for subclasses that say so). */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
