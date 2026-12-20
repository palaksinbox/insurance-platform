package com.palak.insurance.policy.application;

import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.money.Money;

public record SubmitPolicyCommand(String holderName,
                                  ProductType product,
                                  RiskProfile risk,
                                  Money coverageLimit,
                                  PaymentPlan paymentPlan) {
}
