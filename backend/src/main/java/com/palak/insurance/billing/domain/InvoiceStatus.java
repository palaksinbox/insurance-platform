package com.palak.insurance.billing.domain;

/** DUE -> PAID. A paid invoice is final. */
public enum InvoiceStatus {
    DUE, PAID;

    public boolean canMoveTo(InvoiceStatus next) {
        return this == DUE && next == PAID;
    }
}
