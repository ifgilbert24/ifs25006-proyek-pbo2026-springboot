package org.delcom.ifs25006springbootpayroll.domain.service;

import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Kalkulator upah lembur berdasarkan pengali PP 35/2021 dan pembagi 173.
 */
public final class OvertimeCalculator {

    private static final BigDecimal EIGHT = BigDecimal.valueOf(8);
    private static final BigDecimal NINE = BigDecimal.valueOf(9);
    private static final BigDecimal ELEVEN = BigDecimal.valueOf(11);

    private OvertimeCalculator() {
    }

    public static BigDecimal effectiveWeekdayHours(BigDecimal hours, PayrollRules rules) {
        if (hours.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal first = hours.min(BigDecimal.ONE);
        BigDecimal next = hours.subtract(first).max(BigDecimal.ZERO);
        return first.multiply(rules.weekdayFirstHourMultiplier())
                .add(next.multiply(rules.weekdayNextHourMultiplier()));
    }

    public static BigDecimal effectiveRestdayHours(BigDecimal hours, PayrollRules rules) {
        if (hours.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal capped = hours.min(ELEVEN);
        BigDecimal first8 = capped.min(EIGHT);
        BigDecimal hour9 = capped.subtract(first8).max(BigDecimal.ZERO).min(BigDecimal.ONE);
        BigDecimal hour10Plus = capped.subtract(NINE).max(BigDecimal.ZERO);
        return first8.multiply(rules.restdayFirst8Multiplier())
                .add(hour9.multiply(rules.restdayHour9Multiplier()))
                .add(hour10Plus.multiply(rules.restdayHour10PlusMultiplier()));
    }

    public static long calculate(
            long monthlyWage,
            BigDecimal weekdayHours,
            BigDecimal restdayHours,
            PayrollRules rules
    ) {
        BigDecimal totalEffective = effectiveWeekdayHours(weekdayHours, rules)
                .add(effectiveRestdayHours(restdayHours, rules));
        if (totalEffective.compareTo(BigDecimal.ZERO) <= 0) {
            return 0L;
        }
        BigDecimal raw = BigDecimal.valueOf(monthlyWage)
                .multiply(totalEffective)
                .divide(BigDecimal.valueOf(rules.overtimeDivisor()), 10, RoundingMode.HALF_UP);
        return Rounding.rupiah(raw, rules.roundingMode());
    }
}
