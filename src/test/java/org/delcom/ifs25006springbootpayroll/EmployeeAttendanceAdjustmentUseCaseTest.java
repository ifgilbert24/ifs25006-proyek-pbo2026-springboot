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
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ForbiddenException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.usecase.AdjustmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmployeeAttendanceAdjustmentUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-10T03:00:00Z");

    private InMemoryUserRepository userRepo;
    private InMemoryAuditRepository auditRepo;
    private InMemoryDepartmentRepository deptRepo;
    private InMemoryEmployeeRepository empRepo;
    private InMemoryAttendanceRepository attRepo;
    private InMemoryAdjustmentRepository adjRepo;
    private InMemoryPayrollRepository payRepo;
    private InMemoryOpeningBalanceRepository openRepo;
    private InMemoryRuleRepository ruleRepo;
    private Clock clock;

    private DepartmentUseCase deptUc;
    private EmployeeUseCase empUc;
    private AttendanceUseCase attUc;
    private AdjustmentUseCase adjUc;
    private PayrollUseCase payUc;

    private User admin;
    private User hr;
    private User finance;
    private Department eng;

    @BeforeEach
    void setUp() {
        userRepo = new InMemoryUserRepository();
        auditRepo = new InMemoryAuditRepository();
        empRepo = new InMemoryEmployeeRepository();
        deptRepo = new InMemoryDepartmentRepository(empRepo);
        attRepo = new InMemoryAttendanceRepository();
        adjRepo = new InMemoryAdjustmentRepository();
        payRepo = new InMemoryPayrollRepository();
        openRepo = new InMemoryOpeningBalanceRepository();
        ruleRepo = new InMemoryRuleRepository();
        clock = Clock.fixed(NOW, ZoneId.of("Asia/Jakarta"));

        AuthUseCase auth = new AuthUseCase(userRepo, auditRepo, clock);
        UserAdminUseCase userAdmin = new UserAdminUseCase(userRepo, auditRepo, clock);
        admin = auth.ensureRootAdmin("admin", "AdminPass123");
        hr = userAdmin.create(admin, "rina.hr", "Rina HR", Role.HR).user();
        finance = userAdmin.create(admin, "budi.fin", "Budi Finance", Role.FINANCE).user();

        deptUc = new DepartmentUseCase(deptRepo, auditRepo, clock);
        empUc = new EmployeeUseCase(empRepo, deptRepo, openRepo, payRepo, userAdmin, auditRepo, clock);
        attUc = new AttendanceUseCase(attRepo, empRepo, payRepo, auditRepo, clock);
        adjUc = new AdjustmentUseCase(adjRepo, empRepo, payRepo, ruleRepo, auditRepo, clock);
        payUc = new PayrollUseCase(payRepo, empRepo, deptRepo, attRepo, adjRepo, openRepo, ruleRepo, auditRepo, clock);

        eng = deptUc.create(hr, "Engineering");
    }

    private EmployeeUseCase.EmployeeDraft sampleDraft(String name, boolean createAcc, String username) {
        return new EmployeeUseCase.EmployeeDraft(
                name, eng.getId(), "Backend Engineer", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 10), null, PtkpStatus.K1, true, "1234567890123456",
                "3171234567890123", "BCA", "1234567890", name,
                true, true, true, 1, 12_000_000L,
                List.of(new EmployeeAllowance(0, 0, "Jabatan", AllowanceKind.FIXED_MONTHLY, 2_000_000L, true)),
                createAcc, username
        );
    }

    @Test
    void departmentCrudChecksUniquenessAndEmployees() {
        assertEquals(1, deptUc.listAll().size());
        assertThrows(ConflictException.class, () -> deptUc.create(hr, "engineering"));
        Department ops = deptUc.create(admin, "Operasional");
        Department renamed = deptUc.update(admin, ops.getId(), "Operasional Umum");
        assertEquals("Operasional Umum", renamed.getName());
        Department caseRename = deptUc.update(admin, ops.getId(), "OPERASIONAL UMUM");
        assertEquals("OPERASIONAL UMUM", caseRename.getName());
        assertThrows(ConflictException.class, () -> deptUc.update(admin, ops.getId(), "Engineering"));
        assertThrows(EntityNotFoundException.class, () -> deptUc.update(admin, 999, "X"));
        assertThrows(EntityNotFoundException.class, () -> deptUc.delete(admin, 999));

        empUc.create(hr, sampleDraft("Sari", false, null));
        assertThrows(ConflictException.class, () -> deptUc.delete(hr, eng.getId()));
        deptUc.delete(hr, ops.getId());
    }

    @Test
    void employeeLifecycleSensitiveMaskingAndAutoStaleBehavior() {
        EmployeeUseCase.CreatedEmployee created = empUc.create(hr, sampleDraft("Sari Dewi", true, "sari.dewi"));
        assertNotNull(created.temporaryPassword());
        Employee sari = created.employee();

        User empUser = userRepo.findByUsername("sari.dewi").orElseThrow();
        assertEquals(sari.getId(), empUc.getForSelf(empUser).orElseThrow().getId());
        assertEquals(1, empUc.search(finance, new EmployeeFilter("Sari", eng.getId(), EmployeeStatus.ACTIVE), 0, 10).size());
        assertEquals(1, empUc.count(hr, new EmployeeFilter(null, null, null)));

        EmployeeUseCase.EmployeeDetail finView = empUc.get(finance, sari.getId());
        assertFalse(finView.canRevealSensitive());
        assertThrows(ForbiddenException.class, () -> empUc.revealSensitive(finance, sari.getId()));

        EmployeeUseCase.SensitiveFields revealed = empUc.revealSensitive(hr, sari.getId());
        assertEquals("3171234567890123", revealed.nik());

        assertThrows(ConflictException.class, () -> empUc.update(hr, sari.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                "Sari Dewi", eng.getId(), "Staff", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 10), null, EmployeeStatus.ACTIVE, PtkpStatus.K1,
                true, "1234567890123456", "3171234567890123", "BCA", "1234567890", "Sari Dewi",
                true, true, true, 1, 99
        )));

        Employee updated = empUc.update(hr, sari.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                "Sari Dewi Kusuma", eng.getId(), "Senior Engineer", EmploymentType.KONTRAK,
                LocalDate.of(2025, 1, 10), LocalDate.of(2026, 12, 25), EmployeeStatus.ACTIVE, PtkpStatus.K1,
                true, "1234567890123456", "3171234567890123", "BCA", "1234567890", "Sari Dewi Kusuma",
                true, true, true, 1, sari.getVersion()
        ));
        assertEquals(1, empUc.findExpiringContracts(hr, 30).size());
        // Mix of inactive, permanent (no endDate), past contract, and >30d future contract for findExpiringContracts branches
        empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Tetap", eng.getId(), "Dev", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 1), null, PtkpStatus.TK0, false, null,
                "3171234567890991", "BCA", "1111111111", "Tetap",
                false, false, false, 1, 8_000_000L, List.of(), false, null
        ));
        Employee pastContract = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Kontrak Lewat", eng.getId(), "Dev", EmploymentType.KONTRAK,
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 10, 15), PtkpStatus.TK0, false, null,
                "3171234567890992", "BCA", "1111111112", "Kontrak Lewat",
                false, false, false, 1, 8_000_000L, List.of(), false, null
        )).employee();
        empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Kontrak Jauh", eng.getId(), "Dev", EmploymentType.KONTRAK,
                LocalDate.of(2025, 1, 1), LocalDate.of(2027, 6, 1), PtkpStatus.TK0, false, null,
                "3171234567890993", "BCA", "1111111113", "Kontrak Jauh",
                false, false, false, 1, 8_000_000L, List.of(), false, null
        ));
        Employee inactiveEmp = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Nonaktif", eng.getId(), "Dev", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 1), null, PtkpStatus.TK0, false, null,
                "3171234567890994", "BCA", "1111111114", "Nonaktif",
                false, false, false, 1, 8_000_000L, List.of(), false, null
        )).employee();
        empUc.deactivate(hr, inactiveEmp.getId(), LocalDate.of(2026, 10, 1), inactiveEmp.getVersion());
        assertEquals(1, empUc.findExpiringContracts(hr, 30).size());
        assertThrows(EntityNotFoundException.class, () -> empUc.get(hr, 999));
        empUc.deactivate(hr, pastContract.getId(), LocalDate.of(2026, 10, 15), pastContract.getVersion());

        empUc.saveAllowances(hr, sari.getId(), List.of(
                new EmployeeAllowance(0, 0, "Makan", AllowanceKind.PER_PRESENT_DAY, 50_000L, true),
                new EmployeeAllowance(0, 0, "Jabatan", AllowanceKind.FIXED_MONTHLY, 2_000_000L, true)
        ));
        assertEquals(2, empUc.findAllowances(hr, sari.getId()).size());

        empUc.changeSalary(hr, sari.getId(), LocalDate.of(2026, 12, 1), 13_500_000L, "Kenaikan tahunan");
        assertEquals(2, empUc.findSalaryHistory(hr, sari.getId()).size());

        empUc.saveOpeningBalance(hr, sari.getId(), 2026, 6, 60_000_000L, 1_500_000L, 2_000_000L);
        empUc.saveOpeningBalance(hr, sari.getId(), 2026, 6, 62_000_000L, 1_500_000L, 2_100_000L);
        assertEquals(62_000_000L, empUc.findOpeningBalance(hr, sari.getId(), 2026).orElseThrow().getGrossIncome());

        PayrollRun novRun = payUc.createRun(hr, 2026, 11, AttendanceUseCase.countWeekdays(2026, 11));
        attUc.fillFullPresence(hr, 2026, 11);
        payUc.calculate(hr, novRun.getId(), null);

        // DRAFT run + CALCULATED run before effectiveFrom should not trigger stale on earlier month
        payUc.createRun(hr, 2026, 12, AttendanceUseCase.countWeekdays(2026, 12));
        empUc.changeSalary(hr, sari.getId(), LocalDate.of(2027, 1, 1), 13_800_000L, "Kenaikan Jan");
        assertEquals(RunStatus.CALCULATED, payUc.getRun(hr, novRun.getId()).getStatus());

        empUc.changeSalary(hr, sari.getId(), LocalDate.of(2026, 11, 1), 13_000_000L, "Koreksi November");
        PayrollRun novAfterSalary = payUc.getRun(hr, novRun.getId());
        assertEquals(RunStatus.DRAFT, novAfterSalary.getStatus());
        assertTrue(novAfterSalary.isStale());

        assertThrows(ConflictException.class, () -> empUc.deactivate(hr, sari.getId(), LocalDate.of(2026, 12, 20), 0));
        Employee deactivated = empUc.deactivate(hr, sari.getId(), LocalDate.of(2026, 12, 20), updated.getVersion());
        assertEquals(EmployeeStatus.INACTIVE, deactivated.getStatus());
        assertEquals(RunStatus.DRAFT, payUc.getRun(hr, novRun.getId()).getStatus());

        assertThrows(EntityNotFoundException.class, () -> empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "X", 999, "Y", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null, PtkpStatus.TK0,
                false, null, "3171234567890123", "BCA", "12345678", "X", true, true, true, 1, 5_000_000L,
                List.of(), false, null
        )));
    }

    @Test
    void attendanceAndAdjustmentValidationAndLockedPeriodRejection() {
        Employee sari = empUc.create(hr, sampleDraft("Sari", false, null)).employee();
        Employee futureJoin = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Gabung Masa Depan", eng.getId(), "QA", EmploymentType.TETAP,
                LocalDate.of(2026, 12, 5), null, PtkpStatus.TK0, false, null,
                "3171234567890888", "BCA", "8888888888", "Gabung Masa Depan",
                true, true, true, 1, 7_000_000L, List.of(), false, null
        )).employee();
        int wd = AttendanceUseCase.countWeekdays(2026, 11);

        // Operations BEFORE run exists & CSV edge cases (null, 5 cols insert, header-only)
        assertThrows(ValidationException.class, () -> attUc.importCsv(hr, 2026, 11, null));
        assertEquals(0, attUc.importCsv(hr, 2026, 11, "emp_no;hadir;sakit;izin;alpha\n\nno;1;0;0;0\n"));
        assertEquals(1, attUc.fillFullPresence(hr, 2026, 11)); // futureJoin skipped since joinDate > Nov 30
        assertEquals(1, attUc.importCsv(hr, 2026, 11, "\n" + sari.getEmployeeNo() + ";" + wd + ";0;0;0; ; ;ok"));
        Adjustment preRunAdj = adjUc.add(hr, sari.getId(), 2026, 11, AdjustmentKind.EARNING, "Pre", 100_000L, false, "note");
        adjUc.update(hr, preRunAdj.getId(), AdjustmentKind.EARNING, "Pre2", 150_000L, false, "note2");
        adjUc.delete(hr, preRunAdj.getId());
        // Test THR suggestion with daily allowance only
        Employee noFixedEmp = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Harian", eng.getId(), "Ops", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 1), null, PtkpStatus.TK0, false, null,
                "3171234567890889", "BCA", "8888888889", "Harian",
                true, true, true, 1, 6_000_000L,
                List.of(new EmployeeAllowance(0, 0, "Makan", AllowanceKind.PER_PRESENT_DAY, 30_000L, true)),
                false, null
        )).employee();
        assertEquals(6_000_000L, adjUc.suggestThr(hr, noFixedEmp.getId(), LocalDate.of(2026, 11, 30)));
        assertEquals(1, attUc.importCsv(hr, 2026, 11, noFixedEmp.getEmployeeNo() + ";" + wd + ";0;0;0"));

        PayrollRun run = payUc.createRun(hr, 2026, 11, wd);
        // Operations when run is DRAFT (not CALCULATED)
        attUc.upsert(hr, sari.getId(), 2026, 11, wd, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        Adjustment draftAdj = adjUc.add(hr, sari.getId(), 2026, 11, AdjustmentKind.EARNING, "DraftBonus", 100_000L, true, null);
        adjUc.update(hr, draftAdj.getId(), AdjustmentKind.EARNING, "DraftBonus2", 150_000L, true, null);
        adjUc.delete(hr, draftAdj.getId());
        assertEquals(RunStatus.DRAFT, payUc.getRun(hr, run.getId()).getStatus());

        assertThrows(ValidationException.class, () -> attUc.upsert(hr, sari.getId(), 2026, 11,
                wd + 1, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));

        attUc.upsert(hr, sari.getId(), 2026, 11, wd - 1, 1, 0, 0, new BigDecimal("2.0"), BigDecimal.ZERO);
        attUc.upsert(hr, sari.getId(), 2026, 11, wd - 2, 1, 1, 0, new BigDecimal("2.0"), BigDecimal.ZERO);
        assertEquals(2, attUc.listByPeriod(hr, 2026, 11).size());
        assertEquals(0, attUc.fillFullPresence(hr, 2026, 11));

        assertThrows(ValidationException.class, () -> attUc.importCsv(hr, 2026, 11, "  "));
        assertThrows(ValidationException.class, () -> attUc.importCsv(hr, 2026, 11, "EMP-0001;20;0"));
        assertThrows(EntityNotFoundException.class, () -> attUc.importCsv(hr, 2026, 11, "EMP-9999;20;0;0;0"));
        assertThrows(ValidationException.class, () -> attUc.importCsv(hr, 2026, 11, "EMP-0001;" + (wd + 1) + ";0;0;0"));

        String csv = "no;hadir;sakit;izin;alpha;lemburKerja;lemburLibur\n"
                + sari.getEmployeeNo() + ";" + wd + ";0;0;0;3.5;2.0\n";
        assertEquals(1, attUc.importCsv(hr, 2026, 11, csv));

        long thrSuggestion = adjUc.suggestThr(hr, sari.getId(), LocalDate.of(2026, 11, 30));
        assertEquals(14_000_000L, thrSuggestion);
        assertThrows(EntityNotFoundException.class, () -> adjUc.suggestThr(hr, 999, LocalDate.now(clock)));

        assertThrows(EntityNotFoundException.class, () -> adjUc.add(hr, 999, 2026, 11,
                AdjustmentKind.EARNING, "Bonus", 1_000_000L, true, "test"));
        Adjustment bonus = adjUc.add(hr, sari.getId(), 2026, 11, AdjustmentKind.EARNING, "THR", thrSuggestion, true, "THR");
        assertEquals(1, adjUc.listByPeriod(hr, 2026, 11).size());

        PayrollRun calc = payUc.calculate(hr, run.getId(), null);
        adjUc.update(hr, bonus.getId(), AdjustmentKind.EARNING, "THR Final", thrSuggestion, true, "ok");
        assertTrue(payUc.getRun(hr, run.getId()).isStale());

        calc = payUc.calculate(hr, run.getId(), null);
        adjUc.delete(hr, bonus.getId());
        assertTrue(payUc.getRun(hr, run.getId()).isStale());

        payUc.calculate(hr, run.getId(), null);
        assertEquals(0, attUc.fillFullPresence(hr, 2026, 11));
        assertEquals(1, attUc.importCsv(hr, 2026, 11, sari.getEmployeeNo() + "," + wd + ",0,0,0"));
        assertTrue(payUc.getRun(hr, run.getId()).isStale());

        PayrollRun recalc = payUc.calculate(hr, run.getId(), null);
        payUc.approve(finance, recalc.getId(), recalc.getVersion());

        assertThrows(InvalidStateException.class, () -> empUc.changeSalary(hr, sari.getId(), LocalDate.of(2026, 11, 1), 15_000_000L, "Late"));
        assertThrows(InvalidStateException.class, () -> attUc.upsert(hr, sari.getId(), 2026, 11, wd, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(InvalidStateException.class, () -> adjUc.add(hr, sari.getId(), 2026, 11, AdjustmentKind.EARNING, "Late", 100_000L, true, null));
        assertThrows(EntityNotFoundException.class, () -> adjUc.update(hr, 999, AdjustmentKind.EARNING, "X", 100_000L, true, null));
        assertThrows(EntityNotFoundException.class, () -> adjUc.delete(hr, 999));
    }
}
