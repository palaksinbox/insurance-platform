package com.palak.insurance.shared.domain;

import com.palak.insurance.shared.money.Money;

import java.util.List;

/**
 * How the yearly premium is paid. Chosen at quote time (policy module),
 * acted on by billing. Each constant knows how to split a premium.
 */
public enum PaymentPlan {
    ANNUAL(1),
    MONTHLY(12);

    private final int installments;

    PaymentPlan(int installments) {
        this.installments = installments;
    }

    public int installments() {
        return installments;
    }

    public List<Money> split(Money annualPremium) {
        return annualPremium.split(installments);
    }
}
