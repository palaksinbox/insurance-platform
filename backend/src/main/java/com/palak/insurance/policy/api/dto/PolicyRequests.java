package com.palak.insurance.policy.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Small request bodies for lifecycle actions. */
public final class PolicyRequests {

    private PolicyRequests() {
    }

    public record Issue(@NotNull LocalDate effectiveDate) {
    }

    public record Cancel(@NotNull LocalDate cancellationDate) {
    }

    public record Rename(@NotBlank @Size(max = 120) String holderName, @NotNull Long version) {
    }
}
