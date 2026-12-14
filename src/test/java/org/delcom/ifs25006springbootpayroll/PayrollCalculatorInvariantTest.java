package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollInput;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollResult;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.delcom.ifs25006springbootpayroll.domain.service.OvertimeCalculator;
import org.delcom.ifs25006springbootpayroll.domain.service.PayrollCalculator;
import org.delcom.ifs25006springbootpayroll.domain.service.Rounding;
import org.delcom.ifs25006springbootpayroll.domain.service.TaxCalculator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayrollCalculatorInvariantTest {

    private final PayrollRules rules = TestRulesFactory.default2026(true);

    @ParameterizedTest
    @CsvSource({
            "5000000, TK0, true, 0, false, true, true, true",
            "12000000, K1, false, 2, true, false, false, false",
            "25000000, K3, true, 0, false, true, false, true",
            "8500000, TK2, true, 5, true, false, true, false"
    })
    void invariantsHoldAcrossDiverseEmployeeInputs(
            long salary,
            PtkpStatus ptkp,
            boolean hasNpwp,
            int absent,
            boolean lastPeriod,
            boolean bpjsKes,
            boolean bpjsJht,
            boolean bpjsJp
    ) {
        Employee emp = new Employee(
                10, "EMP-0010", null, "Sari Dewi", 2, "Analis",
                EmploymentType.TETAP, LocalDate.of(2024, 1, 1), null,
                EmployeeStatus.ACTIVE, ptkp, hasNpwp, hasNpwp ? "1234567890123456" : null,
                "3171010101900002", "Mandiri", "9876543210", "Sari Dewi",
                bpjsKes, bpjsJht, bpjsJp, 3, 0,
                LocalDateTime.of(2024, 1, 1, 8, 0), LocalDateTime.of(2024, 1, 1, 8, 0)
        );
        YearMonth ym = YearMonth.of(2026, lastPeriod ? 12 : 6);
        AttendanceRecord att = new AttendanceRecord(
                1, 10, ym.getYear(), ym.getMonthValue(),
                20 - absent, 0, 0, absent, new BigDecimal("2.5"), new BigDecimal("8.5")
        );
        List<EmployeeAllowance> allowances = List.of(
                new EmployeeAllowance(1, 10, "Tetap", AllowanceKind.FIXED_MONTHLY, 500_000L, false),
                new EmployeeAllowance(2, 10, "Zero Tetap", AllowanceKind.FIXED_MONTHLY, 0L, true),
                new EmployeeAllowance(3, 10, "Transport", AllowanceKind.PER_PRESENT_DAY, 25_000L, true),
                new EmployeeAllowance(4, 10, "Zero Harian", AllowanceKind.PER_PRESENT_DAY, 0L, false)
        );
        List<Adjustment> adjustments = List.of(
                new Adjustment(1, 10, ym.getYear(), ym.getMonthValue(), AdjustmentKind.EARNING,
                        "Reimburse", 200_000L, false, null, 1, LocalDateTime.now()),
                new Adjustment(2, 10, ym.getYear(), ym.getMonthValue(), AdjustmentKind.DEDUCTION,
                        "Kasbon", 150_000L, false, null, 1, LocalDateTime.now())
        );

        PayrollInput input = new PayrollInput(
                emp, "Keuangan", salary, allowances, att, adjustments,
                ym, 20, YtdFigures.empty(lastPeriod ? 12 : 6), lastPeriod
        );
        PayrollResult first = PayrollCalculator.calculate(input, rules);
        PayrollResult second = PayrollCalculator.calculate(input, rules);

        assertEquals(first.taxableGross(), second.taxableGross());
        assertEquals(first.item().getGrossIncome(), second.item().getGrossIncome());
        assertEquals(first.item().getTotalDeductions(), second.item().getTotalDeductions());
        assertEquals(first.item().getPph21(), second.item().getPph21());
        assertEquals(first.item().getNetPay(), second.item().getNetPay());
        assertEquals(first.item().getEmployerCost(), second.item().getEmployerCost());
        assertEquals(first.item().getLines(), second.item().getLines());
        PayrollItem item = first.item();

        long sumEarn = item.getLines().stream().filter(l -> l.kind() == LineKind.EARNING).mapToLong(PayrollLine::amount).sum();
        long sumDed = item.getLines().stream().filter(l -> l.kind() == LineKind.DEDUCTION).mapToLong(PayrollLine::amount).sum();
        long sumEr = item.getLines().stream().filter(l -> l.kind() == LineKind.EMPLOYER_CONTRIBUTION).mapToLong(PayrollLine::amount).sum();
        long sumTax = item.getLines().stream().filter(l -> l.kind() == LineKind.TAX).mapToLong(PayrollLine::amount).sum();

        assertEquals(item.getGrossIncome(), sumEarn);
        assertEquals(item.getTotalDeductions(), sumDed);
        assertEquals(item.getPph21(), sumTax);
        assertEquals(item.getGrossIncome() - item.getTotalDeductions() - item.getPph21(), item.getNetPay());
        assertEquals(item.getGrossIncome() + sumEr, item.getEmployerCost());
        for (PayrollLine line : item.getLines()) {
            if (line.code() != LineCode.PPH21) {
                assertTrue(line.amount() >= 0L);
            }
        }
    }

    @Test
    void coversEdgeBranchesForProrataThrOvertimeAndTax() {
        Employee emp = new Employee(
                1, "EMP-0001", null, "Adi", 1, "Staff",
                EmploymentType.TETAP, LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 20),
                EmployeeStatus.INACTIVE, PtkpStatus.TK0, true, "1234567890123456", "3171010101900001",
                "BCA", "1234567890", "Adi", false, false, false, 1, 0,
                LocalDateTime.now(), LocalDateTime.now()
        );
        assertEquals(BigDecimal.ZERO, PayrollCalculator.prorata(emp, YearMonth.of(2026, 7)));
        Employee activeContract = new Employee(
                3, "EMP-0003", null, "Kontrak", 1, "Staff",
                EmploymentType.KONTRAK, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, true, "1234567890123456", "3171010101900001",
                "BCA", "1234567890", "Kontrak", false, false, false, 1, 0,
                LocalDateTime.now(), LocalDateTime.now()
        );
        assertEquals(BigDecimal.ONE, PayrollCalculator.prorata(activeContract, YearMonth.of(2026, 11)));
        Employee futureJoin = new Employee(
                2, "EMP-0002", null, "Adi", 1, "Staff",
                EmploymentType.TETAP, LocalDate.of(2026, 8, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, true, "1234567890123456", "3171010101900001",
                "BCA", "1234567890", "Adi", false, false, false, 1, 0,
                LocalDateTime.now(), LocalDateTime.now()
        );
        assertEquals(BigDecimal.ZERO, PayrollCalculator.prorata(futureJoin, YearMonth.of(2026, 7)));
        assertEquals(0L, PayrollCalculator.thr(futureJoin, 10_000_000L, LocalDate.of(2026, 7, 15), rules));
        assertEquals(0L, PayrollCalculator.thr(futureJoin, 10_000_000L, LocalDate.of(2026, 8, 15), rules));
        assertEquals(5_000_000L, PayrollCalculator.thr(futureJoin, 10_000_000L, LocalDate.of(2027, 2, 1), rules));
        assertEquals(10_000_000L, PayrollCalculator.thr(futureJoin, 10_000_000L, LocalDate.of(2027, 8, 1), rules));

        // Non-taxable zero gross on non-last period -> TaxMethod.NONE
        PayrollResult zeroTax = PayrollCalculator.calculate(new PayrollInput(
                futureJoin, "IT", 10_000_000L, List.of(),
                new AttendanceRecord(1, 2, 2026, 7, 0, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO),
                List.of(), YearMonth.of(2026, 7), 22, YtdFigures.empty(0), false
        ), rules);
        assertEquals(TaxMethod.NONE, zeroTax.item().getTaxMethod());
        assertEquals(0L, zeroTax.item().getPph21());

        // Uji cabang OvertimeCalculator <= 0
        assertEquals(BigDecimal.ZERO, OvertimeCalculator.effectiveWeekdayHours(BigDecimal.ZERO, rules));
        assertEquals(BigDecimal.ZERO, OvertimeCalculator.effectiveRestdayHours(BigDecimal.ZERO, rules));

        // Uji Rounding dan TaxCalculator untuk semua jenjang progresif (> 5M) dan tanpa pengembalian negatif
        assertEquals(0L, Rounding.floorToThousand(-500L));
        assertEquals(0L, TaxCalculator.calculateProgressive(0L, rules.progressiveBrackets(), rules.roundingMode()));
        assertEquals(1_794_000_000L, TaxCalculator.calculateProgressive(
                6_000_000_000L, rules.progressiveBrackets(), rules.roundingMode()));
        assertEquals(0L, TaxCalculator.calculateProgressive(
                100_000L, List.of(), rules.roundingMode()));

        PayrollRules noNegativeRules = TestRulesFactory.default2026(false);
        TaxCalculator.TaxOutcome clamped = TaxCalculator.calculate(
                PtkpStatus.TK0, false, 1_000_000L, 0L,
                new YtdFigures(12, 0L, 0L, 500_000L), true, noNegativeRules
        );
        assertEquals(0L, clamped.pph21());

        TaxCalculator.TaxOutcome positiveNoNpwpAnnual = TaxCalculator.calculate(
                PtkpStatus.TK0, false, 100_000_000L, 0L,
                new YtdFigures(12, 0L, 0L, 0L), true, noNegativeRules
        );
        assertTrue(positiveNoNpwpAnnual.pph21() > 0L);

        assertThrows(IllegalStateException.class, () -> TaxCalculator.findTerRate("A", -100L, rules));
        assertNotNullEmployee(emp);
    }

    private void assertNotNullEmployee(Employee e) {
        assertEquals(1, e.getId());
    }
}
