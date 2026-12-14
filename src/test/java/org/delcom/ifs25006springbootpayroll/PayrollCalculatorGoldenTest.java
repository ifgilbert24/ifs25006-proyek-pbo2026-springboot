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
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollInput;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollResult;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.delcom.ifs25006springbootpayroll.domain.service.PayrollCalculator;
import org.delcom.ifs25006springbootpayroll.domain.service.TaxCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Golden test untuk 13 skenario PRD §5.7 dengan angka acuan dari docs/PAYROLL-RULES.md.
 */
class PayrollCalculatorGoldenTest {

    private final PayrollRules rules = TestRulesFactory.default2026(true);
    private final YearMonth nov2026 = YearMonth.of(2026, 11);
    private final YearMonth des2026 = YearMonth.of(2026, 12);

    private Employee emp(PtkpStatus ptkp, boolean hasNpwp, LocalDate joinDate, LocalDate endDate) {
        return new Employee(
                1, "EMP-0001", null, "Budi Santoso", 1, "Staff",
                EmploymentType.TETAP, joinDate, endDate,
                endDate == null ? EmployeeStatus.ACTIVE : EmployeeStatus.INACTIVE,
                ptkp, hasNpwp, hasNpwp ? "1234567890123456" : null, "3171010101900001",
                "BCA", "1234567890", "Budi Santoso",
                true, true, true, 1, 0,
                LocalDateTime.of(2026, 1, 1, 8, 0), LocalDateTime.of(2026, 1, 1, 8, 0)
        );
    }

    private AttendanceRecord att(YearMonth period, int present, int absent, String wdOt, String rdOt) {
        return new AttendanceRecord(
                1, 1, period.getYear(), period.getMonthValue(),
                present, 0, 0, absent,
                new BigDecimal(wdOt), new BigDecimal(rdOt)
        );
    }

    @Test
    void scenario01_tk0LowSalaryZeroPph() {
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "Operasional", 4_500_000L, List.of(), att(nov2026, 21, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(4_704_300L, res.taxableGross());
        assertEquals(0L, res.item().getPph21());
        assertEquals(180_000L, res.item().getTotalDeductions());
        assertEquals(4_320_000L, res.item().getNetPay());
        assertEquals(4_960_800L, res.item().getEmployerCost());
    }

    @Test
    void scenario02_k1WithFixedAndDailyAllowances() {
        List<EmployeeAllowance> allowances = List.of(
                new EmployeeAllowance(1, 1, "Tunjangan Jabatan", AllowanceKind.FIXED_MONTHLY, 1_000_000L, true),
                new EmployeeAllowance(2, 1, "Uang Makan", AllowanceKind.PER_PRESENT_DAY, 50_000L, true)
        );
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.K1, true, LocalDate.of(2025, 1, 1), null),
                "Keuangan", 8_000_000L, allowances, att(nov2026, 20, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(10_000_000L, res.item().getGrossIncome());
        assertEquals(360_000L, res.item().getTotalDeductions());
        assertEquals(10_408_600L, res.taxableGross());
        assertEquals(156_129L, res.item().getPph21());
        assertEquals(9_483_871L, res.item().getNetPay());
    }

    @Test
    void scenario03_terCategoriesA_B_C() {
        PayrollResult resA = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "IT", 10_000_000L, List.of(), att(nov2026, 21, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);
        PayrollResult resB = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.K1, true, LocalDate.of(2025, 1, 1), null),
                "IT", 10_000_000L, List.of(), att(nov2026, 21, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);
        PayrollResult resC = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.K3, true, LocalDate.of(2025, 1, 1), null),
                "IT", 10_000_000L, List.of(), att(nov2026, 21, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(10_454_000L, resA.taxableGross());
        assertEquals(261_350L, resA.item().getPph21());
        assertEquals(156_810L, resB.item().getPph21());
        assertEquals(156_810L, resC.item().getPph21());
    }

    @Test
    void scenario04_aboveBpjsKesAndJpCaps() {
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "IT", 15_000_000L, List.of(), att(nov2026, 21, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(530_863L, res.item().getTotalDeductions());
        assertEquals(15_561_000L, res.taxableGross());
        assertEquals(1_089_270L, res.item().getPph21());
        assertEquals(13_379_867L, res.item().getNetPay());
    }

    @Test
    void scenario05_withoutNpwpSurcharge20Percent() {
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, false, LocalDate.of(2025, 1, 1), null),
                "IT", 10_000_000L, List.of(), att(nov2026, 21, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(313_620L, res.item().getPph21());
    }

    @Test
    void scenario06_overtimeWeekdayRestdayCombined() {
        PayrollResult wd = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "Ops", 8_650_000L, List.of(), att(nov2026, 21, 0, "3.0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);
        PayrollResult rd = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "Ops", 8_650_000L, List.of(), att(nov2026, 21, 0, "0", "10.0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);
        PayrollResult both = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "Ops", 8_650_000L, List.of(), att(nov2026, 21, 0, "3.0", "10.0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(275_000L, lineAmount(wd, LineCode.OVERTIME));
        assertEquals(1_150_000L, lineAmount(rd, LineCode.OVERTIME));
        assertEquals(1_425_000L, lineAmount(both, LineCode.OVERTIME));
    }

    @Test
    void scenario07_absentDaysDeductionAndLowerTaxableGross() {
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "Ops", 6_300_000L, List.of(), att(nov2026, 19, 2, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(11), false
        ), rules);

        assertEquals(600_000L, lineAmount(res, LineCode.ABSENCE));
        assertEquals(852_000L, res.item().getTotalDeductions());
        assertEquals(5_986_020L, res.taxableGross());
        assertEquals(44_895L, res.item().getPph21());
        assertEquals(5_403_105L, res.item().getNetPay());
    }

    @Test
    void scenario08_prorataMidMonthJoinAndMidMonthResignAnnual() {
        PayrollResult joinedMid = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2026, 11, 16), null),
                "Ops", 10_000_000L, List.of(), att(nov2026, 10, 0, "0", "0"),
                List.of(), nov2026, 21, YtdFigures.empty(1), false
        ), rules);
        assertEquals(5_000_000L, lineAmount(joinedMid, LineCode.BASIC));
        assertEquals(0L, joinedMid.item().getPph21());
        assertEquals(4_800_000L, joinedMid.item().getNetPay());

        PayrollResult resignedMid = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 11, 15)),
                "Ops", 10_000_000L, List.of(), att(nov2026, 10, 0, "0", "0"),
                List.of(), nov2026, 21,
                new YtdFigures(11, 104_540_000L, 3_000_000L, 2_613_500L), true
        ), rules);
        assertEquals(TaxMethod.ANNUAL, resignedMid.item().getTaxMethod());
        assertEquals(5_000_000L, lineAmount(resignedMid, LineCode.BASIC));
        assertEquals(-257_100L, resignedMid.item().getPph21());
    }

    @Test
    void scenario09_exactTerAndProgressiveBracketBoundaries() {
        assertEquals(BigDecimal.ZERO.setScale(4), TaxCalculator.findTerRate("A", 5_400_000L, rules));
        assertEquals(new BigDecimal("0.0025"), TaxCalculator.findTerRate("A", 5_400_001L, rules));
        assertEquals(new BigDecimal("0.0025"), TaxCalculator.findTerRate("A", 5_650_000L, rules));

        assertEquals(3_000_000L, TaxCalculator.calculateProgressive(
                60_000_000L, rules.progressiveBrackets(), rules.roundingMode()));
        assertEquals(31_500_000L, TaxCalculator.calculateProgressive(
                250_000_000L, rules.progressiveBrackets(), rules.roundingMode()));
    }

    @Test
    void scenario10_decemberWithLargeBonus() {
        Adjustment bonus = new Adjustment(
                1, 1, 2026, 12, AdjustmentKind.EARNING, "Bonus Tahunan",
                20_000_000L, true, "Bonus kinerja", 1, LocalDateTime.now()
        );
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "IT", 10_000_000L, List.of(), att(des2026, 22, 0, "0", "0"),
                List.of(bonus), des2026, 22,
                new YtdFigures(12, 114_994_000L, 3_300_000L, 2_874_850L), true
        ), rules);

        assertEquals(30_000_000L, res.item().getGrossIncome());
        assertEquals(30_454_000L, res.taxableGross());
        assertEquals(3_402_350L, res.item().getPph21());
    }

    @Test
    void scenario11_openingBalanceJulyMigrationMatchesFullYear() {
        YtdFigures migrated = new YtdFigures(
                12,
                62_724_000L + 52_270_000L,
                1_800_000L + 1_500_000L,
                1_568_100L + 1_306_750L
        );
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "IT", 10_000_000L, List.of(), att(des2026, 22, 0, "0", "0"),
                List.of(), des2026, 22, migrated, true
        ), rules);

        assertEquals(402_350L, res.item().getPph21());
    }

    @Test
    void scenario12_decemberNegativePphRefund() {
        PayrollResult res = PayrollCalculator.calculate(new PayrollInput(
                emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null),
                "Ops", 6_000_000L, List.of(), att(des2026, 22, 0, "0", "0"),
                List.of(), des2026, 22,
                new YtdFigures(12, 11 * 6_272_400L, 11 * 180_000L, 1_200_000L), true
        ), rules);

        assertEquals(-432_750L, res.item().getPph21());
        assertEquals(6_192_750L, res.item().getNetPay());
    }

    @Test
    void scenario13_twelveMonthReconciliation() {
        Employee employee = emp(PtkpStatus.TK0, true, LocalDate.of(2025, 1, 1), null);
        long totalTax = 0L;
        long ytdGross = 0L;
        long ytdJhtJp = 0L;
        for (int month = 1; month <= 12; month++) {
            YearMonth ym = YearMonth.of(2026, month);
            boolean last = month == 12;
            PayrollResult r = PayrollCalculator.calculate(new PayrollInput(
                    employee, "IT", 10_000_000L, List.of(), att(ym, 20, 0, "0", "0"),
                    List.of(), ym, 20, new YtdFigures(month, ytdGross, ytdJhtJp, totalTax), last
            ), rules);
            ytdGross += r.taxableGross();
            ytdJhtJp += lineAmount(r, LineCode.BPJS_JHT_EMP) + lineAmount(r, LineCode.BPJS_JP_EMP);
            totalTax += r.item().getPph21();
        }
        assertEquals(3_277_200L, totalTax);
    }

    private long lineAmount(PayrollResult result, LineCode code) {
        return result.item().getLines().stream()
                .filter(l -> l.code() == code)
                .mapToLong(l -> l.amount())
                .sum();
    }
}
