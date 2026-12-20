package com.palak.insurance.shared.error;

/** A loss that the policy did not cover on the date it happened. */
public class NotCoveredException extends BusinessRuleException {

    public NotCoveredException(String message) {
        super(message);
    }
}
