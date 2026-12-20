package com.palak.insurance.shared.error;

/** The caller edited an old copy: someone else changed the record after it was loaded. */
public class StaleVersionException extends BusinessRuleException {

    public StaleVersionException(String entity, long expected, Long actual) {
        super(entity + " was changed by someone else (you had version " + expected
                + ", current is " + actual + "). Reload and try again.");
    }
}
