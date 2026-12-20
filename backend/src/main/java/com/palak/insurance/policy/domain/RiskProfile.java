package com.palak.insurance.policy.domain;

import java.time.Year;

/** What the insurer knows about the risk. Immutable and valid by construction. */
public record RiskProfile(int driverAge, int vehicleYear, int accidentsLast3Years) {

    public RiskProfile {
        if (driverAge < 18 || driverAge > 100) {
            throw new IllegalArgumentException("Driver age must be between 18 and 100");
        }
        if (vehicleYear < 1980) {
            throw new IllegalArgumentException("Vehicle year must be 1980 or later");
        }
        if (accidentsLast3Years < 0) {
            throw new IllegalArgumentException("Accidents cannot be negative");
        }
    }

    public int vehicleAgeIn(Year year) {
        return Math.max(0, year.getValue() - vehicleYear);
    }
}
