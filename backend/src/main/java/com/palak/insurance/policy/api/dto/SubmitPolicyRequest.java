package com.palak.insurance.policy.api.dto;

import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.shared.domain.PaymentPlan;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SubmitPolicyRequest(
        @NotBlank @Size(max = 120) String holderName,
        ProductType product,
        @Min(18) @Max(100) int driverAge,
        @Min(1980) int vehicleYear,
        @PositiveOrZero @Max(20) int accidentsLast3Years,
        @NotNull @Positive BigDecimal coverageLimit,
        @NotNull PaymentPlan paymentPlan) {
}
