package org.delcom.ifs25006springbootpayroll.domain.service;

import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.TaxBracket;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Kalkulator PPh 21 metode TER bulanan dan rekonsiliasi tahunan Pasal 17 (true-up).
 */
public final class TaxCalculator {

    private TaxCalculator() {
    }

    public record TaxOutcome(TaxMethod method, long pph21) {
    }

    public static TaxOutcome calculate(
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            long taxableGross,
            long empJhtJpThisMonth,
            YtdFigures ytd,
            boolean isLastTaxPeriod,
            PayrollRules rules
    ) {
        if (isLastTaxPeriod) {
            long annualTax = calculateAnnualTrueUp(
                    ptkpStatus, hasNpwp, taxableGross, empJhtJpThisMonth, ytd, rules
            );
            return new TaxOutcome(TaxMethod.ANNUAL, annualTax);
        }
        if (taxableGross <= 0L) {
            return new TaxOutcome(TaxMethod.NONE, 0L);
        }
        BigDecimal terRate = findTerRate(ptkpStatus.terCategory(), taxableGross, rules);
        long tax = Rounding.rupiah(BigDecimal.valueOf(taxableGross).multiply(terRate), rules.roundingMode());
        if (!hasNpwp) {
            tax = applyNoNpwpSurcharge(tax, rules);
        }
        return new TaxOutcome(TaxMethod.TER, tax);
    }

    public static BigDecimal findTerRate(String category, long grossAmount, PayrollRules rules) {
        List<TerRate> rates = rules.terRatesByCategory().get(category);
        for (TerRate entry : rates) {
            if (entry.matches(grossAmount)) {
                return entry.rate();
            }
        }
        throw new IllegalStateException("Rentang tarif TER tidak ditemukan untuk kategori " + category);
    }

    public static long calculateProgressive(long pkp, List<TaxBracket> brackets, RoundingMode mode) {
        if (pkp <= 0L) {
            return 0L;
        }
        long remaining = pkp;
        long previousCap = 0L;
        BigDecimal totalTax = BigDecimal.ZERO;
        for (TaxBracket bracket : brackets) {
            if (remaining <= 0L) {
                break;
            }
            long taxableInSlice;
            if (bracket.upperBound() == null) {
                taxableInSlice = remaining;
            } else {
                long sliceMax = bracket.upperBound() - previousCap;
                taxableInSlice = Math.min(remaining, sliceMax);
                previousCap = bracket.upperBound();
            }
            totalTax = totalTax.add(BigDecimal.valueOf(taxableInSlice).multiply(bracket.rate()));
            remaining -= taxableInSlice;
        }
        return Rounding.rupiah(totalTax, mode);
    }

    private static long calculateAnnualTrueUp(
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            long taxableGross,
            long empJhtJpThisMonth,
            YtdFigures ytd,
            PayrollRules rules
    ) {
        long annualGross = Math.max(0L, ytd.prevTaxableGross() + taxableGross);
        long maxJobExpense = rules.jobExpenseMonthlyCap() * ytd.monthsWorkedInYear();
        long rawJobExpense = Rounding.rupiah(
                BigDecimal.valueOf(annualGross).multiply(rules.jobExpenseRate()),
                rules.roundingMode()
        );
        long jobExpense = Math.min(rawJobExpense, maxJobExpense);
        long pensionDeduction = ytd.prevEmployeeJhtJp() + empJhtJpThisMonth;
        long netIncome = Math.max(0L, annualGross - jobExpense - pensionDeduction);
        long ptkp = rules.ptkpAnnual().get(ptkpStatus);
        long pkp = Rounding.floorToThousand(Math.max(0L, netIncome - ptkp));

        long annualTax = calculateProgressive(pkp, rules.progressiveBrackets(), rules.roundingMode());
        if (!hasNpwp) {
            annualTax = applyNoNpwpSurcharge(annualTax, rules);
        }
        long diff = annualTax - ytd.prevPph21Paid();
        if (!rules.allowNegativePph() && diff < 0L) {
            return 0L;
        }
        return diff;
    }

    private static long applyNoNpwpSurcharge(long tax, PayrollRules rules) {
        return Rounding.rupiah(
                BigDecimal.valueOf(tax).multiply(BigDecimal.ONE.add(rules.noNpwpSurcharge())),
                rules.roundingMode()
        );
    }
}
