package com.pharmapack.qms.closing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The closing arithmetic: variance = starting - good - reject - unused; yield = good / (starting - unused). */
public record LotYield(BigDecimal variance, BigDecimal percent, boolean withinLimits) {

    public static LotYield of(BigDecimal starting, BigDecimal unused, BigDecimal good, BigDecimal reject, BigDecimal min, BigDecimal max) {
        BigDecimal used = starting.subtract(unused);
        if (used.signum() <= 0) throw new IllegalArgumentException("The unused quantity must be smaller than the starting quantity");
        BigDecimal scaled = good.multiply(BigDecimal.valueOf(100));
        // The limits are compared without rounding: 94.996 % shows as 95.00 but is still below 95.
        boolean within = scaled.compareTo(min.multiply(used)) >= 0 && scaled.compareTo(max.multiply(used)) <= 0;
        return new LotYield(used.subtract(good).subtract(reject), scaled.divide(used, 2, RoundingMode.HALF_UP), within);
    }
}
