package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAuditRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryPayrollRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryRuleRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRepositoryTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 1, 9, 0);

    @Test
    void coversUserDepartmentEmployeeAndOpeningBalanceInMemory() {
        InMemoryUserRepository users = new InMemoryUserRepository();
        User u = users.save(new User(0, "rina", "h", "Rina", Role.HR, null, true, false, 0, null, now));
        assertTrue(users.findById(u.getId()).isPresent());
        assertTrue(users.findById(null).isEmpty());
        assertTrue(users.findByUsername("RINA").isPresent());
        assertEquals(1, users.countActiveByRole(Role.HR));
        assertEquals(0, users.countActiveByRole(Role.FINANCE));
        users.save(new User(0, "off", "h", "Off", Role.HR, null, false, false, 0, null, now));
        assertEquals(1, users.countActiveByRole(Role.HR));
        assertFalse(users.deleteById(null));
        assertTrue(users.deleteById(u.getId()));

        InMemoryEmployeeRepository emps = new InMemoryEmployeeRepository();
        InMemoryDepartmentRepository depts = new InMemoryDepartmentRepository(emps);
        Department d = depts.save(new Department(0, "Teknologi"));
        assertTrue(depts.findByNameIgnoreCase("teknologi").isPresent());
        assertTrue(depts.findByNameIgnoreCase("lainnya").isEmpty());
        assertEquals(0, depts.countEmployees(d.getId()));

        Employee e1 = new Employee(
                0, emps.nextEmployeeNo(), u.getId(), "Budi", d.getId(), "Engineer",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900001", "BCA", "12345678", "Budi",
                true, true, true, 1, 0, now, now
        );
        SalaryRecord sal1 = new SalaryRecord(0, 0, LocalDate.of(2025, 1, 1), 8_000_000L, "Awal", 1, now);
        EmployeeAllowance allow1 = new EmployeeAllowance(0, 0, "Makan", AllowanceKind.PER_PRESENT_DAY, 50_000L, true);
        Employee saved = emps.createWithInitialSalary(e1, sal1, List.of(allow1));
        assertEquals(1, depts.countEmployees(d.getId()));
        assertTrue(emps.findByUserId(u.getId()).isPresent());
        assertTrue(emps.findByUserId(999).isEmpty());
        assertEquals(1, emps.findAllowances(saved.getId()).size());
        assertTrue(emps.findEffectiveSalary(saved.getId(), LocalDate.of(2026, 11, 30)).isPresent());
        assertTrue(emps.findEffectiveSalary(saved.getId(), LocalDate.of(2024, 12, 31)).isEmpty());

        // Karyawan kedua dengan id == 0 via save, dan userId null
        Employee e2 = emps.save(new Employee(
                0, emps.nextEmployeeNo(), null, "Candra", d.getId() + 1, "Staff",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900002", "BNI", "87654321", "Candra",
                true, true, true, 1, 0, now, now
        ));
        Employee e3 = emps.save(new Employee(
                999, emps.nextEmployeeNo(), null, "Dina", d.getId() + 1, "Staff",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900003", "BNI", "87654322", "Dina",
                true, true, true, 1, 0, now, now
        ));
        emps.saveSalaryRecord(new SalaryRecord(0, e2.getId(), LocalDate.of(2026, 1, 1), 6_000_000L, "Awal", 1, now));
        assertTrue(emps.findByUserId(1).isPresent());
        assertEquals(1, depts.countEmployees(d.getId()));
        assertTrue(emps.deleteById(e2.getId()));
        assertTrue(emps.deleteById(e3.getId()));

        SalaryRecord sal2 = emps.saveSalaryRecord(new SalaryRecord(10, saved.getId(), LocalDate.of(2026, 6, 1), 9_000_000L, "Naik", 1, now));
        assertEquals(2, emps.findSalaryHistory(saved.getId()).size());
        assertThrows(ConflictException.class, () -> emps.saveSalaryRecord(sal2));

        Employee staleCopy = new Employee(
                saved.getId(), saved.getEmployeeNo(), null, "Budi Stale", d.getId(), "Engineer",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900001", "BCA", "12345678", "Budi",
                true, true, true, 1, 0, now, now
        );
        emps.save(new Employee(
                saved.getId(), saved.getEmployeeNo(), null, "Budi Baru", d.getId(), "Engineer",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900001", "BCA", "12345678", "Budi",
                true, true, true, 1, 0, now, now
        ));
        assertThrows(ConflictException.class, () -> emps.save(staleCopy));

        assertEquals(1, emps.search(null, 0, 10).size());
        assertEquals(1, emps.search(new EmployeeFilter(null, null, null), 0, 10).size());
        assertEquals(1, emps.search(new EmployeeFilter("budi", d.getId(), EmployeeStatus.ACTIVE), 0, 10).size());
        assertEquals(1, emps.search(new EmployeeFilter("EMP-0001", null, null), 0, 10).size());
        assertEquals(0, emps.count(new EmployeeFilter("tidakada", 99, EmployeeStatus.INACTIVE)));
        assertEquals(0, emps.count(new EmployeeFilter("   ", 99, EmployeeStatus.ACTIVE)));
        assertEquals(0, emps.count(new EmployeeFilter("budi", d.getId(), EmployeeStatus.INACTIVE)));

        InMemoryOpeningBalanceRepository obs = new InMemoryOpeningBalanceRepository();
        OpeningBalance ob = obs.save(new OpeningBalance(0, saved.getId(), 2026, 6, 60_000_000L, 1_800_000L, 1_500_000L));
        assertTrue(obs.findByEmployeeAndYear(saved.getId(), 2026).isPresent());
        assertTrue(obs.findByEmployeeAndYear(saved.getId(), 2025).isEmpty());
        assertTrue(obs.findByEmployeeAndYear(999, 2026).isEmpty());
        assertEquals(1, obs.findAll().size());
        assertTrue(obs.deleteById(ob.getId()));
    }

    @Test
    void coversAttendanceAdjustmentPayrollRuleAndAuditInMemory() {
        InMemoryAttendanceRepository atts = new InMemoryAttendanceRepository();
        AttendanceRecord att = atts.save(new AttendanceRecord(0, 1, 2026, 11, 20, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertTrue(atts.findByEmployeeAndPeriod(1, 2026, 11).isPresent());
        assertTrue(atts.findByEmployeeAndPeriod(2, 2026, 11).isEmpty());
        assertTrue(atts.findByEmployeeAndPeriod(1, 2025, 11).isEmpty());
        assertTrue(atts.findByEmployeeAndPeriod(1, 2026, 10).isEmpty());
        assertEquals(1, atts.findByPeriod(2026, 11).size());
        assertEquals(0, atts.findByPeriod(2025, 11).size());
        assertEquals(0, atts.findByPeriod(2026, 10).size());
        assertTrue(atts.deleteById(att.getId()));

        InMemoryAdjustmentRepository adjs = new InMemoryAdjustmentRepository();
        Adjustment adj = adjs.save(new Adjustment(0, 1, 2026, 11, AdjustmentKind.EARNING, "Bonus", 1000L, true, null, 1, now));
        assertEquals(1, adjs.findByPeriod(2026, 11).size());
        assertEquals(0, adjs.findByPeriod(2025, 11).size());
        assertEquals(0, adjs.findByPeriod(2026, 10).size());
        assertEquals(1, adjs.findByEmployeeAndPeriod(1, 2026, 11).size());
        assertEquals(0, adjs.findByEmployeeAndPeriod(2, 2026, 11).size());
        assertEquals(0, adjs.findByEmployeeAndPeriod(1, 2025, 11).size());
        assertEquals(0, adjs.findByEmployeeAndPeriod(1, 2026, 10).size());
        assertTrue(adjs.deleteById(adj.getId()));

        InMemoryPayrollRepository payrolls = new InMemoryPayrollRepository();
        assertTrue(payrolls.findLastApprovedOrPaidRun().isEmpty());
        PayrollRun jan = payrolls.save(new PayrollRun(0, 2026, 1, RunStatus.DRAFT, 21, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, now));
        assertTrue(payrolls.findByPeriod(2026, 1).isPresent());
        assertTrue(payrolls.findByPeriod(2025, 1).isEmpty());
        assertTrue(payrolls.findByPeriod(2026, 2).isEmpty());

        jan.markCalculated(10, now, LocalDate.of(2026, 1, 31), 10_000_000L, 300_000L, 9_500_000L, 200_000L, 10_500_000L);
        PayrollItem janItem = new PayrollItem(
                0, 0, 1, "EMP-0001", "Budi", "IT", "Dev", PtkpStatus.TK0, true,
                "BCA", "12345678", "Budi", 10_000_000L, 10_000_000L, 300_000L, 200_000L, 9_500_000L, 10_500_000L,
                TaxMethod.TER, List.of(
                new PayrollLine(LineKind.EARNING, LineCode.BASIC, "Gaji", 10_000_000L, true),
                new PayrollLine(LineKind.EARNING, LineCode.ADJ_EARNING, "Reimburse", 100_000L, false),
                new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_KES_ER, "Kes ER", 400_000L, true),
                new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_JHT_ER, "JHT ER", 370_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.ABSENCE, "Alpha", 100_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_KES_EMP, "Kes Emp", 100_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_JHT_EMP, "JHT Emp", 200_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_JP_EMP, "JP Emp", 100_000L, false),
                new PayrollLine(LineKind.TAX, LineCode.PPH21, "PPh", 200_000L, false)
        ));
        jan = payrolls.saveCalculatedRun(jan, List.of(janItem));
        assertEquals(0L, payrolls.findYtd(1, 2026, 12).prevPph21Paid());

        jan.approve(20, now);
        jan = payrolls.save(jan);
        assertTrue(payrolls.findPaidItemsByEmployeeId(1).isEmpty());
        YtdFigures ytd = payrolls.findYtd(1, 2026, 12);
        assertEquals(10_300_000L, ytd.prevTaxableGross());
        assertEquals(300_000L, ytd.prevEmployeeJhtJp());
        assertEquals(200_000L, ytd.prevPph21Paid());
        assertEquals(0L, payrolls.findYtd(999, 2026, 12).prevPph21Paid());
        assertEquals(0L, payrolls.findYtd(1, 2025, 12).prevPph21Paid());
        assertEquals(0L, payrolls.findYtd(1, 2026, 1).prevPph21Paid());
        assertTrue(payrolls.findLastApprovedOrPaidRun().isPresent());

        jan.markPaid(20, now);
        jan = payrolls.save(jan);
        assertEquals(1, payrolls.findPaidItemsByEmployeeId(1).size());
        assertTrue(payrolls.findPaidItemsByEmployeeId(999).isEmpty());
        assertEquals(1, payrolls.findItemsByRunId(jan.getId()).size());
        int savedItemId = payrolls.findItemsByRunId(jan.getId()).getFirst().getId();
        assertTrue(payrolls.findItemById(savedItemId).isPresent());
        assertTrue(payrolls.findItemById(99999).isEmpty());

        // Simpan run yang id-nya baru agar cabang existing == null tercover
        PayrollRun extra = payrolls.save(new PayrollRun(888, 2026, 2, RunStatus.DRAFT, 20, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, now));
        assertTrue(payrolls.findLastApprovedOrPaidRun().isPresent());
        assertTrue(payrolls.deleteById(extra.getId()));

        PayrollRun staleRun = new PayrollRun(jan.getId(), 2026, 1, RunStatus.PAID, 21, 1, 10, now, 20, now, 20, now, null, null, 0, 0, 0, 0, 0, 0, now);
        assertThrows(ConflictException.class, () -> payrolls.save(staleRun));
        assertTrue(payrolls.deleteById(jan.getId()));
        assertFalse(payrolls.deleteById(jan.getId()));

        InMemoryRuleRepository rules = new InMemoryRuleRepository();
        assertEquals("HALF_UP", rules.loadRules(LocalDate.of(2026, 12, 14)).roundingMode().name());
        assertThrows(IllegalStateException.class, () -> rules.loadRules(LocalDate.of(2020, 1, 1)));
        assertTrue(rules.findTerRates("A", LocalDate.of(2020, 1, 1)).isEmpty());
        assertTrue(rules.findTerRates("Z", LocalDate.of(2026, 12, 14)).isEmpty());
        assertFalse(rules.findAllRules().isEmpty());
        assertFalse(rules.findTerRates("A", LocalDate.of(2026, 12, 14)).isEmpty());
        rules.saveRuleVersion(new RuleEntry("MINIMUM_WAGE", "5500000", LocalDate.of(2025, 1, 1), "Update"));
        rules.saveRuleVersion(new RuleEntry("MINIMUM_WAGE", "5700000", LocalDate.of(2026, 1, 1), "Update 2"));
        assertEquals(5_700_000L, rules.loadRules(LocalDate.of(2026, 12, 14)).minimumWage());

        InMemoryAuditRepository audits = new InMemoryAuditRepository();
        audits.append(new AuditLog(0, 1, "Admin", AuditAction.RUN_PAID, "PayrollRun", "1", "ok", now));
        audits.append(new AuditLog(0, 2, "Rina", AuditAction.RUN_CREATED, "PayrollRun", "2", "ok", now.plusSeconds(1)));
        assertEquals(2, audits.count(null));
        assertEquals(2, audits.search(new AuditFilter(null, null, null, null), 0, 10).size());
        assertEquals(2, audits.search(new AuditFilter(null, null, "   ", null), 0, 10).size());
        assertEquals(1, audits.search(new AuditFilter(now.toLocalDate(), now.toLocalDate(), "adm", AuditAction.RUN_PAID), 0, 10).size());
        assertEquals(0, audits.count(new AuditFilter(now.toLocalDate().plusDays(1), now.toLocalDate().minusDays(1), "zzz", AuditAction.RUN_REJECTED)));
        assertEquals(0, audits.count(new AuditFilter(now.toLocalDate(), now.toLocalDate().minusDays(1), "adm", AuditAction.RUN_PAID)));
        assertEquals(0, audits.count(new AuditFilter(now.toLocalDate(), now.toLocalDate(), "adm", AuditAction.RUN_REJECTED)));
    }
}
