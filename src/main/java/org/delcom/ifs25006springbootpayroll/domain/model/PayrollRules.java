package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Potret seluruh tarif, batas, dan parameter regulasi payroll yang berlaku pada tanggal tertentu.
 */
public record PayrollRules(
        LocalDate effectiveDate,
        Map<PtkpStatus, Long> ptkpAnnual,
        List<TaxBracket> progressiveBrackets,
        BigDecimal jobExpenseRate,
        long jobExpenseMonthlyCap,
        BigDecimal noNpwpSurcharge,
        BigDecimal bpjsKesEmpRate,
        BigDecimal bpjsKesErRate,
        long bpjsKesCap,
        BigDecimal bpjsJhtEmpRate,
        BigDecimal bpjsJhtErRate,
        BigDecimal bpjsJpEmpRate,
        BigDecimal bpjsJpErRate,
        long bpjsJpCap,
        Map<Integer, BigDecimal> jkkRatesByClass,
        BigDecimal bpjsJkmRate,
        int overtimeDivisor,
        BigDecimal weekdayFirstHourMultiplier,
        BigDecimal weekdayNextHourMultiplier,
        BigDecimal restdayFirst8Multiplier,
        BigDecimal restdayHour9Multiplier,
        BigDecimal restdayHour10PlusMultiplier,
        BigDecimal overtimeWeekdayWarnLimit,
        RoundingMode roundingMode,
        Map<String, List<TerRate>> terRatesByCategory,
        long minimumWage,
        boolean allowNegativePph
) {
}
