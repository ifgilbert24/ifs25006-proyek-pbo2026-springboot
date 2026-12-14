package org.delcom.ifs25006springbootpayroll.domain.service;

import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollInput;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollResult;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.ScenarioResult;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Simulator biaya gaji deterministik berbasis PayrollCalculator untuk proyeksi dan skenario tanpa menyentuh basis data.
 */
public final class ScenarioSimulator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private ScenarioSimulator() {
    }

    public static ScenarioResult simulateHire(
            String label,
            int addCount,
            long monthlyBasic,
            PtkpStatus ptkp,
            PayrollRules rules,
            int months,
            boolean includeThr
    ) {
        if (addCount <= 0 || monthlyBasic <= 0L || months <= 0) {
            throw new ValidationException("Jumlah karyawan, gaji pokok, dan durasi bulan simulasi harus positif.");
        }
        PayrollResult single = calculateSynthetic(label, monthlyBasic, ptkp, true, rules);
        long mGross = single.item().getGrossIncome() * addCount;
        long mTax = single.item().getPph21() * addCount;
        long mNet = single.item().getNetPay() * addCount;
        long mCost = single.item().getEmployerCost() * addCount;
        long thrExtra = includeThr ? monthlyBasic * addCount : 0L;
        return new ScenarioResult(label, addCount, mGross, mTax, mNet, mCost, mCost * months + thrExtra, months);
    }

    public static ScenarioResult simulateSalaryRaise(
            String label,
            List<PayrollItem> baseline,
            BigDecimal raisePercent,
            PayrollRules rules,
            int months
    ) {
        if (baseline == null || baseline.isEmpty() || months <= 0 || raisePercent == null) {
            throw new ValidationException("Data dasar run, persentase kenaikan, dan durasi bulan wajib valid.");
        }
        BigDecimal factor = BigDecimal.ONE.add(raisePercent.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        long mGross = 0L;
        long mTax = 0L;
        long mNet = 0L;
        long mCost = 0L;
        for (PayrollItem item : baseline) {
            long newBasic = Math.max(1L, Rounding.rupiah(BigDecimal.valueOf(item.getBasicSalary()).multiply(factor), rules.roundingMode()));
            PayrollResult res = calculateSynthetic(item.getDepartmentName(), newBasic, item.getPtkpStatus(), item.isHasNpwp(), rules);
            mGross += res.item().getGrossIncome();
            mTax += res.item().getPph21();
            mNet += res.item().getNetPay();
            mCost += res.item().getEmployerCost();
        }
        return new ScenarioResult(label, baseline.size(), mGross, mTax, mNet, mCost, mCost * months, months);
    }

    private static PayrollResult calculateSynthetic(
            String deptName,
            long basicSalary,
            PtkpStatus ptkp,
            boolean hasNpwp,
            PayrollRules rules
    ) {
        LocalDateTime now = LocalDateTime.of(2026, 6, 1, 9, 0);
        Employee emp = new Employee(
                0, "EMP-SIM", null, "Simulasi", 1, "Karyawan", EmploymentType.TETAP,
                LocalDate.of(2024, 1, 1), null, EmployeeStatus.ACTIVE, ptkp,
                hasNpwp, hasNpwp ? "123456789012345" : null, "3171234567890001", "BCA", "1234567890", "Simulasi",
                true, true, true, 1, 0, now, now
        );
        AttendanceRecord att = new AttendanceRecord(0, 0, 2026, 6, 22, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        return PayrollCalculator.calculate(
                new PayrollInput(emp, deptName, basicSalary, List.of(), att, List.of(), YearMonth.of(2026, 6), 22, YtdFigures.empty(0), false),
                rules
        );
    }
}
