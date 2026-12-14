package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PayrollPresenterTest {

    private final PayrollPresenter p = new PayrollPresenter();

    @Test
    void formatsMoneyPercentsDatesAndMasks() {
        assertEquals("Rp 12.500.000", p.rupiah(12_500_000L));
        assertEquals("Rp 0", p.rupiah(0L));
        assertEquals("\u2212Rp 1.000", p.rupiah(-1_000L));

        assertEquals("Rp 500.000", p.compactRupiah(500_000L));
        assertEquals("Rp 12,5 jt", p.compactRupiah(12_500_000L));
        assertEquals("\u2212Rp 1,5 M", p.compactRupiah(-1_500_000_000L));

        assertEquals("4,00%", p.percent(new BigDecimal("0.04")));
        assertEquals("Desember 2026", p.periodLabel(2026, 12));
        assertEquals("-", p.date(null));
        assertEquals("14 Des 2026", p.date(LocalDate.of(2026, 12, 14)));
        assertEquals("-", p.dateTime(null));
        assertEquals("14 Des 2026 09:45", p.dateTime(LocalDateTime.of(2026, 12, 14, 9, 45)));

        assertEquals("-", p.maskNik(null));
        assertEquals("-", p.maskNik("  "));
        assertEquals("1234", p.maskNik("1234"));
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u20220001", p.maskNik("3171010101900001"));
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022456", p.maskNpwp("123456789012456"));
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u20227890", p.maskAccount("1234567890"));
    }

    @Test
    void translatesAllEnumsToIndonesianLabels() {
        for (RunStatus s : RunStatus.values()) {
            assertFalse(p.statusLabel(s).isBlank());
        }
        for (EmployeeStatus s : EmployeeStatus.values()) {
            assertFalse(p.employeeStatusLabel(s).isBlank());
        }
        for (EmploymentType t : EmploymentType.values()) {
            assertFalse(p.employmentTypeLabel(t).isBlank());
        }
        for (TaxMethod m : TaxMethod.values()) {
            assertFalse(p.taxMethodLabel(m).isBlank());
        }
        for (PtkpStatus pt : PtkpStatus.values()) {
            assertFalse(p.ptkpLabel(pt).isBlank());
        }
        for (Role r : Role.values()) {
            assertFalse(p.roleLabel(r).isBlank());
        }
        for (LineCode c : LineCode.values()) {
            assertFalse(p.lineCodeLabel(c).isBlank());
        }
        for (AuditAction a : AuditAction.values()) {
            assertFalse(p.auditActionLabel(a).isBlank());
        }
    }
}
