package org.delcom.ifs25006springbootpayroll.domain.service;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollInput;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollResult;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Mesin hitung murni dan deterministik untuk penghasilan, potongan, BPJS, PPh 21, dan usulan THR.
 */
public final class PayrollCalculator {

    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

    private PayrollCalculator() {
    }

    public static BigDecimal prorata(Employee employee, YearMonth period) {
        LocalDate periodStart = period.atDay(1);
        LocalDate periodEnd = period.atEndOfMonth();
        LocalDate effectiveStart = employee.getJoinDate().isAfter(periodStart)
                ? employee.getJoinDate()
                : periodStart;
        LocalDate effectiveEnd = employee.getEndDate() != null && employee.getEndDate().isBefore(periodEnd)
                ? employee.getEndDate()
                : periodEnd;
        if (effectiveStart.isAfter(effectiveEnd)) {
            return BigDecimal.ZERO;
        }
        if (effectiveStart.equals(periodStart) && effectiveEnd.equals(periodEnd)) {
            return BigDecimal.ONE;
        }
        long activeDays = ChronoUnit.DAYS.between(effectiveStart, effectiveEnd) + 1;
        return BigDecimal.valueOf(activeDays)
                .divide(BigDecimal.valueOf(period.lengthOfMonth()), 10, RoundingMode.HALF_UP);
    }

    public static long thr(Employee employee, long monthlyWage, LocalDate referenceDate, PayrollRules rules) {
        if (referenceDate.isBefore(employee.getJoinDate())) {
            return 0L;
        }
        Period tenure = Period.between(employee.getJoinDate(), referenceDate);
        long months = tenure.getYears() * 12L + tenure.getMonths();
        if (months >= 12L) {
            return monthlyWage;
        }
        if (months < 1L) {
            return 0L;
        }
        BigDecimal raw = BigDecimal.valueOf(monthlyWage)
                .multiply(BigDecimal.valueOf(months))
                .divide(TWELVE, 10, RoundingMode.HALF_UP);
        return Rounding.rupiah(raw, rules.roundingMode());
    }

    public static PayrollResult calculate(PayrollInput input, PayrollRules rules) {
        Employee emp = input.employee();
        RoundingMode mode = rules.roundingMode();
        BigDecimal prorata = prorata(emp, input.period());
        AttendanceRecord att = input.attendance();
        List<PayrollLine> lines = new ArrayList<>();

        long basicLine = Rounding.rupiah(BigDecimal.valueOf(input.basicSalary()).multiply(prorata), mode);
        lines.add(new PayrollLine(LineKind.EARNING, LineCode.BASIC, "Gaji Pokok", basicLine, true));

        long fixedFullSum = 0L;
        long wage = basicLine;

        for (EmployeeAllowance allowance : input.allowances()) {
            if (allowance.getKind() == AllowanceKind.FIXED_MONTHLY) {
                fixedFullSum += allowance.getAmount();
                long amt = Rounding.rupiah(BigDecimal.valueOf(allowance.getAmount()).multiply(prorata), mode);
                if (amt > 0L) {
                    wage += amt;
                    lines.add(new PayrollLine(
                            LineKind.EARNING, LineCode.ALLOWANCE_FIXED, allowance.getName(), amt, allowance.isTaxable()
                    ));
                }
            } else {
                long amt = allowance.getAmount() * att.getPresentDays();
                if (amt > 0L) {
                    lines.add(new PayrollLine(
                            LineKind.EARNING, LineCode.ALLOWANCE_DAILY, allowance.getName(), amt, allowance.isTaxable()
                    ));
                }
            }
        }

        long monthlyWage = input.basicSalary() + fixedFullSum;
        long overtime = OvertimeCalculator.calculate(
                monthlyWage, att.getOvertimeWeekdayHours(), att.getOvertimeRestdayHours(), rules
        );
        if (overtime > 0L) {
            lines.add(new PayrollLine(LineKind.EARNING, LineCode.OVERTIME, "Lembur", overtime, true));
        }

        for (Adjustment adj : input.adjustments()) {
            if (adj.getKind() == AdjustmentKind.EARNING) {
                lines.add(new PayrollLine(
                        LineKind.EARNING, LineCode.ADJ_EARNING, adj.getName(), adj.getAmount(), adj.isTaxable()
                ));
            }
        }

        long absenceAmount = 0L;
        if (att.getAbsentDays() > 0) {
            BigDecimal rawAbsence = BigDecimal.valueOf(monthlyWage)
                    .multiply(BigDecimal.valueOf(att.getAbsentDays()))
                    .divide(BigDecimal.valueOf(input.workingDays()), 10, RoundingMode.HALF_UP);
            absenceAmount = Rounding.rupiah(rawAbsence, mode);
            lines.add(new PayrollLine(LineKind.DEDUCTION, LineCode.ABSENCE, "Potongan Alpha", absenceAmount, false));
        }

        BpjsCalculator.BpjsOutcome bpjs = BpjsCalculator.calculate(emp, wage, rules);
        lines.addAll(bpjs.lines());

        for (Adjustment adj : input.adjustments()) {
            if (adj.getKind() == AdjustmentKind.DEDUCTION) {
                lines.add(new PayrollLine(
                        LineKind.DEDUCTION, LineCode.ADJ_DEDUCTION, adj.getName(), adj.getAmount(), false
                ));
            }
        }

        long grossIncome = 0L;
        long taxableEarnings = 0L;
        long totalDeductions = 0L;
        long totalEmployerContrib = 0L;
        for (PayrollLine line : lines) {
            if (line.kind() == LineKind.EARNING) {
                grossIncome += line.amount();
                if (line.taxable()) {
                    taxableEarnings += line.amount();
                }
            } else if (line.kind() == LineKind.DEDUCTION) {
                totalDeductions += line.amount();
            } else {
                totalEmployerContrib += line.amount();
            }
        }

        long taxableGross = taxableEarnings - absenceAmount + bpjs.erTaxablePremiTotal();
        TaxCalculator.TaxOutcome tax = TaxCalculator.calculate(
                emp.getPtkpStatus(),
                emp.isHasNpwp(),
                taxableGross,
                bpjs.empJhtJpTotal(),
                input.ytd(),
                input.isLastTaxPeriod(),
                rules
        );
        lines.add(new PayrollLine(LineKind.TAX, LineCode.PPH21, "PPh 21", tax.pph21(), false));

        long netPay = grossIncome - totalDeductions - tax.pph21();
        long employerCost = grossIncome + totalEmployerContrib;

        PayrollItem item = new PayrollItem(
                0,
                0,
                emp.getId(),
                emp.getEmployeeNo(),
                emp.getFullName(),
                input.departmentName(),
                emp.getPositionTitle(),
                emp.getPtkpStatus(),
                emp.isHasNpwp(),
                emp.getBankName(),
                emp.getBankAccountNo(),
                emp.getBankAccountHolder(),
                input.basicSalary(),
                grossIncome,
                totalDeductions,
                tax.pph21(),
                netPay,
                employerCost,
                tax.method(),
                lines
        );
        return new PayrollResult(item, taxableGross);
    }
}
