package com.palak.insurance.shared.error;

/** An amount above what is allowed: the coverage limit or the amount claimed. */
public class LimitExceededException extends BusinessRuleException {

    public LimitExceededException(String message) {
        super(message);
    }
}
