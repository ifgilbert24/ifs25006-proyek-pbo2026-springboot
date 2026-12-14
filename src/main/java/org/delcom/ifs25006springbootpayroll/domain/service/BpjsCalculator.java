package org.delcom.ifs25006springbootpayroll.domain.service;

import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Kalkulator iuran BPJS Kesehatan dan BPJS Ketenagakerjaan (karyawan dan perusahaan).
 */
public final class BpjsCalculator {

    private BpjsCalculator() {
    }

    public record BpjsOutcome(
            List<PayrollLine> lines,
            long empJhtJpTotal,
            long erTaxablePremiTotal
    ) {
    }

    public static BpjsOutcome calculate(Employee employee, long wage, PayrollRules rules) {
        List<PayrollLine> lines = new ArrayList<>();
        RoundingMode mode = rules.roundingMode();
        long empJhtJp = 0L;
        long erTaxablePremi = 0L;

        if (employee.isBpjsKesehatan()) {
            long kesBase = Math.min(wage, rules.bpjsKesCap());
            long kesEmp = Rounding.rupiah(BigDecimal.valueOf(kesBase).multiply(rules.bpjsKesEmpRate()), mode);
            long kesEr = Rounding.rupiah(BigDecimal.valueOf(kesBase).multiply(rules.bpjsKesErRate()), mode);
            lines.add(new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_KES_EMP, "BPJS Kesehatan (Karyawan)", kesEmp, false));
            lines.add(new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_KES_ER, "BPJS Kesehatan (Perusahaan)", kesEr, true));
            erTaxablePremi += kesEr;
        }

        if (employee.isBpjsJht()) {
            long jhtEmp = Rounding.rupiah(BigDecimal.valueOf(wage).multiply(rules.bpjsJhtEmpRate()), mode);
            long jhtEr = Rounding.rupiah(BigDecimal.valueOf(wage).multiply(rules.bpjsJhtErRate()), mode);
            lines.add(new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_JHT_EMP, "BPJS JHT (Karyawan)", jhtEmp, false));
            lines.add(new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_JHT_ER, "BPJS JHT (Perusahaan)", jhtEr, false));
            empJhtJp += jhtEmp;
        }

        if (employee.isBpjsJp()) {
            long jpBase = Math.min(wage, rules.bpjsJpCap());
            long jpEmp = Rounding.rupiah(BigDecimal.valueOf(jpBase).multiply(rules.bpjsJpEmpRate()), mode);
            long jpEr = Rounding.rupiah(BigDecimal.valueOf(jpBase).multiply(rules.bpjsJpErRate()), mode);
            lines.add(new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_JP_EMP, "BPJS JP (Karyawan)", jpEmp, false));
            lines.add(new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_JP_ER, "BPJS JP (Perusahaan)", jpEr, false));
            empJhtJp += jpEmp;
        }

        if (employee.isBpjsJht() || employee.isBpjsJp()) {
            BigDecimal jkkRate = rules.jkkRatesByClass().get(employee.getJkkRiskClass());
            long jkkEr = Rounding.rupiah(BigDecimal.valueOf(wage).multiply(jkkRate), mode);
            long jkmEr = Rounding.rupiah(BigDecimal.valueOf(wage).multiply(rules.bpjsJkmRate()), mode);
            lines.add(new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_JKK_ER, "BPJS JKK (Perusahaan)", jkkEr, true));
            lines.add(new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_JKM_ER, "BPJS JKM (Perusahaan)", jkmEr, true));
            erTaxablePremi += jkkEr + jkmEr;
        }

        return new BpjsOutcome(lines, empJhtJp, erTaxablePremi);
    }
}
