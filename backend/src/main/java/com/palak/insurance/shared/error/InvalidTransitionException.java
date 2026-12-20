package com.palak.insurance.shared.error;

/** A status change that the state machine does not allow, e.g. issuing an unquoted policy. */
public class InvalidTransitionException extends BusinessRuleException {

    public InvalidTransitionException(String entity, Enum<?> from, Enum<?> to) {
        super(entity + " cannot move from " + from + " to " + to);
    }
}
