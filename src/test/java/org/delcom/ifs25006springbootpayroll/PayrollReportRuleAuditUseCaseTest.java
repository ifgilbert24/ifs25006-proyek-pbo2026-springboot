package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAuditRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryPayrollRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryRuleRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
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
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.BankMismatchWarning;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.delcom.ifs25006springbootpayroll.usecase.AdjustmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuditUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ReportUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.RuleUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayrollReportRuleAuditUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-14T04:00:00Z");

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

    private EmployeeUseCase empUc;
    private AttendanceUseCase attUc;
    private AdjustmentUseCase adjUc;
    private PayrollUseCase payUc;
    private PayslipUseCase slipUc;
    private ReportUseCase reportUc;
    private RuleUseCase ruleUc;
    private AuditUseCase auditUc;

    private User admin;
    private User hr;
    private User finance;
    private User finance2;
    private Department financeDept;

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
        finance2 = userAdmin.create(admin, "citra.fin", "Citra Finance", Role.FINANCE).user();

        DepartmentUseCase deptUc = new DepartmentUseCase(deptRepo, auditRepo, clock);
        financeDept = deptUc.create(hr, "Keuangan");

        empUc = new EmployeeUseCase(empRepo, deptRepo, openRepo, payRepo, userAdmin, auditRepo, clock);
        attUc = new AttendanceUseCase(attRepo, empRepo, payRepo, auditRepo, clock);
        adjUc = new AdjustmentUseCase(adjRepo, empRepo, payRepo, ruleRepo, auditRepo, clock);
        payUc = new PayrollUseCase(payRepo, empRepo, deptRepo, attRepo, adjRepo, openRepo, ruleRepo, auditRepo, clock);
        slipUc = new PayslipUseCase(payRepo, empRepo);
        reportUc = new ReportUseCase(payRepo, auditRepo, new PayrollPresenter(), clock);
        ruleUc = new RuleUseCase(ruleRepo, payRepo, auditRepo, clock);
        auditUc = new AuditUseCase(auditRepo, clock);
    }

    @Test
    void readinessChecksMakerCheckerApprovalRejectionBankMismatchAndReports() {
        assertThrows(ValidationException.class, () -> payUc.createRun(hr, 2027, 1, 21));
        assertThrows(EntityNotFoundException.class, () -> payUc.getRun(hr, 999));

        // RuleUseCase before any approved run + null branches
        assertThrows(ValidationException.class, () -> ruleUc.addVersion(admin, null, "1", LocalDate.of(2027, 1, 1), null));
        assertThrows(ValidationException.class, () -> ruleUc.addVersion(admin, "X", null, LocalDate.of(2027, 1, 1), null));
        assertThrows(ValidationException.class, () -> ruleUc.addVersion(admin, "X", "", LocalDate.of(2027, 1, 1), null));
        assertThrows(ValidationException.class, () -> ruleUc.addVersion(admin, "X", "1", null, null));
        ruleUc.addVersion(admin, "NOTE_LESS_RULE", "100", LocalDate.of(2026, 12, 1), null);

        // Pre-run readiness with missing salary, excessive attendance, future join, expired inactive, and endDate variants
        Employee noSalaryEmp = empRepo.save(new Employee(
                0, "EMP-9001", null, "Tanpa Gaji", financeDept.getId(), "Staf",
                EmploymentType.KONTRAK, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 10),
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171234567890901",
                "BCA", "9001000001", "Tanpa Gaji", true, true, true, 1, 0,
                java.time.LocalDateTime.now(clock), java.time.LocalDateTime.now(clock)
        ));
        empRepo.save(new Employee(
                0, "EMP-9002", null, "Gabung Januari", financeDept.getId(), "Staf",
                EmploymentType.TETAP, LocalDate.of(2027, 1, 5), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171234567890902",
                "BCA", "9001000002", "Gabung Januari", true, true, true, 1, 0,
                java.time.LocalDateTime.now(clock), java.time.LocalDateTime.now(clock)
        ));
        empRepo.save(new Employee(
                0, "EMP-9003", null, "Berhenti Lama", financeDept.getId(), "Staf",
                EmploymentType.KONTRAK, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 10, 1),
                EmployeeStatus.INACTIVE, PtkpStatus.TK0, false, null, "3171234567890903",
                "BCA", "9001000003", "Berhenti Lama", true, true, true, 1, 0,
                java.time.LocalDateTime.now(clock), java.time.LocalDateTime.now(clock)
        ));
        // Attendance 23 days filled before creating 20-day run triggers totalDays > workingDays error
        attUc.upsert(hr, noSalaryEmp.getId(), 2026, 12, 23, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        List<ReadinessIssue> preRunIssues = payUc.readiness(hr, 2026, 12);
        assertTrue(preRunIssues.stream().anyMatch(i -> i.message().contains("gaji pokok")));
        PayrollRun tempRun20 = payUc.createRun(hr, 2026, 12, 20);
        List<ReadinessIssue> overDaysIssues = payUc.readiness(hr, 2026, 12);
        assertTrue(overDaysIssues.stream().anyMatch(i -> i.message().contains("melebihi jumlah hari kerja")));
        payUc.deleteRun(hr, tempRun20.getId());
        // Remove temporary pre-run test employees/attendance so main scenario stays clean
        empRepo.deleteById(noSalaryEmp.getId());
        empRepo.findAll().forEach(e -> {
            if (e.getEmployeeNo().startsWith("EMP-90")) {
                empRepo.deleteById(e.getId());
            }
        });
        attRepo.findByPeriod(2026, 12).forEach(a -> attRepo.deleteById(a.getId()));

        PayrollRun decRun = payUc.createRun(hr, 2026, 12, 22);
        assertThrows(ConflictException.class, () -> payUc.createRun(hr, 2026, 12, 22));

        EmployeeUseCase.CreatedEmployee ce1 = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Sari", financeDept.getId(), "Akuntan", EmploymentType.KONTRAK,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 30), PtkpStatus.TK0,
                true, "1234567890123456", "3171234567890123", "BCA", "1234567890", "Nama Lain",
                true, true, true, 1, 3_000_000L, List.of(), true, "sari.emp"
        ));
        Employee sari = ce1.employee();
        User sariUser = userRepo.findByUsername("sari.emp").orElseThrow();

        // Kontrak berakhir sebelum periode tapi masih ACTIVE
        empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Kontrak Lama", financeDept.getId(), "Staf", EmploymentType.KONTRAK,
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 10, 31), PtkpStatus.TK0,
                false, null, "3171234567890124", "BCA", "1234567891", "Kontrak Lama",
                false, false, false, 1, 5_000_000L, List.of(), false, null
        ));

        List<ReadinessIssue> initialIssues = payUc.readiness(hr, 2026, 12);
        assertTrue(initialIssues.stream().anyMatch(i -> i.severity() == Severity.ERROR));
        assertTrue(initialIssues.stream().anyMatch(i -> i.severity() == Severity.WARNING));

        assertThrows(ValidationException.class, () -> payUc.calculate(hr, decRun.getId(), null));

        // Deactivate Kontrak Lama and fix attendance
        Employee expired = empRepo.findAll().get(1);
        empUc.deactivate(hr, expired.getId(), LocalDate.of(2026, 10, 31), expired.getVersion());

        attUc.upsert(hr, sari.getId(), 2026, 12, 22, 0, 0, 0, new BigDecimal("80.0"), BigDecimal.ZERO);
        List<ReadinessIssue> warningsOnly = payUc.readiness(hr, 2026, 12);
        assertTrue(warningsOnly.stream().noneMatch(i -> i.severity() == Severity.ERROR));
        assertTrue(warningsOnly.stream().anyMatch(i -> i.message().contains("lembur")));
        assertTrue(warningsOnly.stream().anyMatch(i -> i.message().contains("upah minimum")));
        assertTrue(warningsOnly.stream().anyMatch(i -> i.message().contains("berakhir")));

        // Negative netPay blocks approval
        adjUc.add(hr, sari.getId(), 2026, 12, AdjustmentKind.DEDUCTION, "Potongan besar", 10_000_000L, false, "kasbon");
        List<int[]> ticks = new ArrayList<>();
        PayrollRun calculatedNeg = payUc.calculate(hr, decRun.getId(), (done, total) -> ticks.add(new int[]{done, total}));
        assertEquals(1, ticks.size());
        assertEquals(RunStatus.CALCULATED, calculatedNeg.getStatus());

        assertThrows(ValidationException.class, () -> payUc.approve(finance, calculatedNeg.getId(), calculatedNeg.getVersion()));

        // Hapus potongan agar netPay positif, tapi tetap stale sampai hitung ulang
        int negAdjId = adjUc.listByPeriod(hr, 2026, 12).getFirst().getId();
        adjUc.delete(hr, negAdjId);
        PayrollRun staleRun = payUc.getRun(hr, decRun.getId());
        assertThrows(ValidationException.class, () -> payUc.approve(finance, staleRun.getId(), staleRun.getVersion()));

        PayrollRun cleanCalc = payUc.calculate(hr, decRun.getId(), null);
        // Cek approval checks mismatch jumlah karyawan setelah tambah karyawan baru
        EmployeeUseCase.CreatedEmployee budiEmp = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Andi", financeDept.getId(), "Analis", EmploymentType.TETAP,
                LocalDate.of(2026, 1, 1), null, PtkpStatus.K0,
                true, "1234567890123457", "3171234567890125", "Mandiri", "9876543210", "Andi",
                true, true, true, 1, 8_000_000L, List.of(), false, null
        ));
        attUc.fillFullPresence(hr, 2026, 12);
        assertEquals(2, payUc.approvalChecks(hr, cleanCalc.getId()).size());

        PayrollRun calcWithAll = payUc.calculate(hr, cleanCalc.getId(), null);
        assertThrows(ForbiddenException.class, () -> payUc.approve(admin, calcWithAll.getId(), calcWithAll.getVersion()));
        assertThrows(ForbiddenException.class, () -> payUc.approve(hr, calcWithAll.getId(), calcWithAll.getVersion()));

        assertThrows(ConflictException.class, () -> payUc.reject(finance, calcWithAll.getId(), 999, "Ada koreksi"));
        PayrollRun rejected = payUc.reject(finance, calcWithAll.getId(), calcWithAll.getVersion(), "Cek ulang tunjangan");
        assertEquals(RunStatus.DRAFT, rejected.getStatus());

        PayrollRun recalc2 = payUc.calculate(hr, rejected.getId(), null);
        final PayrollRun rForConflict = recalc2;
        assertThrows(ConflictException.class, () -> payUc.approve(finance, rForConflict.getId(), 999));

        PayrollRun approved = payUc.approve(finance, recalc2.getId(), recalc2.getVersion());
        assertEquals(RunStatus.APPROVED, approved.getStatus());

        // Sebelum PAID, employee belum melihat slip sendiri, tapi HR/Finance bisa melihat
        User unlinkedEmp = new UserAdminUseCase(userRepo, auditRepo, clock).create(admin, "emp.nolink", "Tanpa Link", Role.EMPLOYEE).user();
        User otherLinkedEmpUser = new UserAdminUseCase(userRepo, auditRepo, clock).create(admin, "emp.other", "Karyawan Lain", Role.EMPLOYEE).user();
        assertTrue(slipUc.mySlips(sariUser).isEmpty());
        assertTrue(slipUc.mySlips(unlinkedEmp).isEmpty());
        PayrollItem sariItem = payUc.listItems(hr, approved.getId()).stream()
                .filter(i -> i.getEmployeeId() == sari.getId())
                .findFirst().orElseThrow();
        assertEquals(sariItem.getId(), slipUc.slip(hr, sariItem.getId()).item().getId());
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(null, sariItem.getId()));
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(sariUser, sariItem.getId()));
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(unlinkedEmp, sariItem.getId()));
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(admin, sariItem.getId()));
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(sariUser, 999));
        User inactiveAdmin = userRepo.findByUsername("admin").orElseThrow();
        User deactivatedSari = new User(sariUser.getId(), sariUser.getUsername(), sariUser.getPasswordHash(),
                sariUser.getFullName(), Role.EMPLOYEE, null, false, false, 0, null, java.time.LocalDateTime.now(clock));
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(deactivatedSari, sariItem.getId()));

        // Buat karyawan tambahan setelah approved tidak masuk item, lalu tes bank mismatch per field
        EmployeeUseCase.CreatedEmployee third = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Tiga", financeDept.getId(), "Staf", EmploymentType.TETAP,
                LocalDate.of(2026, 1, 1), null, PtkpStatus.TK0, false, null,
                "3171234567890199", "BCA", "7777777777", "Tiga", true, true, true, 1, 6_000_000L,
                List.of(), true, "emp.other2"
        ));
        empUc.deactivate(hr, third.employee().getId(), LocalDate.of(2026, 12, 20), third.employee().getVersion());

        // Ubah rekening Andi setelah APPROVED -> bankName diff, lalu hapus dan tes bankAccountNo diff + bankAccountHolder diff + unchanged
        Employee andi = budiEmp.employee();
        Employee andi1 = empUc.update(hr, andi.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                "Andi", financeDept.getId(), "Analis", EmploymentType.TETAP,
                LocalDate.of(2026, 1, 1), null, EmployeeStatus.ACTIVE, PtkpStatus.K0,
                true, "1234567890123457", "3171234567890125", "BRI", "9876543210", "Andi",
                true, true, true, 1, andi.getVersion()
        ));
        assertEquals(1, payUc.previewBankMismatches(finance, approved.getId()).size());
        Employee andi2 = empUc.update(hr, andi.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                "Andi", financeDept.getId(), "Analis", EmploymentType.TETAP,
                LocalDate.of(2026, 1, 1), null, EmployeeStatus.ACTIVE, PtkpStatus.K0,
                true, "1234567890123457", "3171234567890125", "Mandiri", "5555555555", "Andi",
                true, true, true, 1, andi1.getVersion()
        ));
        assertEquals(1, payUc.previewBankMismatches(finance, approved.getId()).size());
        Employee andi3 = empUc.update(hr, andi.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                "Andi", financeDept.getId(), "Analis", EmploymentType.TETAP,
                LocalDate.of(2026, 1, 1), null, EmployeeStatus.ACTIVE, PtkpStatus.K0,
                true, "1234567890123457", "3171234567890125", "Mandiri", "9876543210", "Andi Berbeda",
                true, true, true, 1, andi2.getVersion()
        ));
        assertEquals(1, payUc.previewBankMismatches(finance, approved.getId()).size());
        empUc.update(hr, andi.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                "Andi", financeDept.getId(), "Analis", EmploymentType.TETAP,
                LocalDate.of(2026, 1, 1), null, EmployeeStatus.ACTIVE, PtkpStatus.K0,
                true, "1234567890123457", "3171234567890125", "Mandiri", "9876543210", "Andi",
                true, true, true, 1, andi3.getVersion()
        ));
        assertEquals(0, payUc.previewBankMismatches(finance, approved.getId()).size());

        final PayrollRun rApproved = approved;
        assertThrows(ValidationException.class, () -> payUc.markPaid(finance, rApproved.getId(), rApproved.getVersion(), null));
        assertThrows(ValidationException.class, () -> payUc.markPaid(finance, rApproved.getId(), rApproved.getVersion(), LocalDate.of(2026, 12, 31)));
        assertThrows(ConflictException.class, () -> payUc.markPaid(finance, rApproved.getId(), 999, LocalDate.of(2026, 12, 14)));
        assertThrows(InvalidStateException.class, () -> payUc.calculate(hr, rApproved.getId(), null));
        assertThrows(InvalidStateException.class, () -> payUc.deleteRun(hr, rApproved.getId()));

        PayrollRun paid = payUc.markPaid(finance2, approved.getId(), approved.getVersion(), LocalDate.of(2026, 12, 14));
        assertEquals(RunStatus.PAID, paid.getStatus());

        // Sekarang Sari bisa melihat slip & YTD, tapi non-pemilik EMPLOYEE tetap ditolak
        User otherEmpUser = userRepo.findByUsername("emp.other2").orElseThrow();
        assertThrows(EntityNotFoundException.class, () -> slipUc.slip(otherEmpUser, sariItem.getId()));
        assertEquals(1, slipUc.mySlips(sariUser).size());
        assertEquals(sariItem.getId(), slipUc.slip(sariUser, sariItem.getId()).item().getId());
        YtdSummary ytd = slipUc.ytdSummary(sariUser, 2026);
        assertEquals(1, ytd.paidMonths());
        assertEquals(0, slipUc.ytdSummary(sariUser, 2025).paidMonths());
        assertTrue(slipUc.mySlips(finance).isEmpty());

        // Laporan dan RuleUseCase
        assertEquals(2, reportUc.periodSummary(finance, paid.getId()).employeeCount());
        assertEquals(1, reportUc.departmentSummary(finance, paid.getId()).size());
        assertEquals(2, reportUc.bpjsRecap(hr, paid.getId()).size());
        assertEquals(2, reportUc.pphRecap(finance, paid.getId()).size());
        assertEquals(2, reportUc.bankTransferRows(finance, paid.getId()).size());
        assertThrows(EntityNotFoundException.class, () -> reportUc.periodSummary(finance, 999));

        assertFalse(ruleUc.listRules(finance).isEmpty());
        assertFalse(ruleUc.listTerRates(hr, "A", LocalDate.of(2026, 12, 31)).isEmpty());
        assertTrue(ruleUc.current(admin, LocalDate.of(2026, 12, 31)).ptkpAnnual().containsKey(PtkpStatus.TK0));
        assertThrows(ValidationException.class, () -> ruleUc.addVersion(admin, "", "1", LocalDate.of(2027, 1, 1), "note"));
        assertThrows(ValidationException.class, () -> ruleUc.addVersion(admin, "MIN_WAGE", "5000000", LocalDate.of(2026, 12, 15), "terlalu cepat"));
        ruleUc.addVersion(admin, "MIN_WAGE", "5500000", LocalDate.of(2027, 1, 1), "UMP 2027");

        auditUc.record(admin, AuditAction.USER_UPDATED, "System", "1", "Catatan manual");
        assertTrue(auditUc.count(finance, new AuditFilter(null, null, null, null)) > 0);
        assertFalse(auditUc.search(admin, new AuditFilter(null, null, null, AuditAction.BANK_EXPORTED), 0, 10).isEmpty());
        // Also test previewBankMismatches when employee record is missing, plus approvalChecks with active employee past endDate
        empRepo.deleteById(andi.getId());
        assertEquals(0, payUc.previewBankMismatches(finance, approved.getId()).size());
    }

    @Test
    void nonDecemberCalculationWithResigningMidYearAndJoinedMidYear() {
        PayrollRun novRun = payUc.createRun(hr, 2026, 11, 21);
        assertEquals(1, payUc.listRuns(hr).size());
        assertThrows(InvalidStateException.class, () -> reportUc.bankTransferRows(finance, novRun.getId()));

        Employee resignedMid = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Resign Nov", financeDept.getId(), "Staf", EmploymentType.TETAP,
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 11, 15), PtkpStatus.TK0, false, null,
                "3171234567890771", "BCA", "7771000001", "Resign Nov", true, true, true, 1, 7_000_000L,
                List.of(), false, null
        )).employee();
        empUc.deactivate(hr, resignedMid.getId(), LocalDate.of(2026, 11, 15), resignedMid.getVersion());

        Employee endedEarlier = empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Resign Okt", financeDept.getId(), "Staf", EmploymentType.KONTRAK,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 10, 20), PtkpStatus.TK0, false, null,
                "3171234567890772", "BCA", "7771000002", "Resign Okt", false, false, false, 1, 7_000_000L,
                List.of(), false, null
        )).employee();
        empUc.deactivate(hr, endedEarlier.getId(), LocalDate.of(2026, 10, 20), endedEarlier.getVersion());

        empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                "Aktif Tetap", financeDept.getId(), "Staf", EmploymentType.TETAP,
                LocalDate.of(2026, 2, 1), null, PtkpStatus.K0, true, "1234567890123773",
                "3171234567890773", "BCA", "7771000003", "Aktif Tetap", true, true, true, 1, 9_000_000L,
                List.of(), false, null
        ));

        attUc.upsert(hr, resignedMid.getId(), 2026, 11, 10, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        attUc.fillFullPresence(hr, 2026, 11);
        PayrollRun calculated = payUc.calculate(hr, novRun.getId(), null);
        assertEquals(2, payUc.listItems(hr, calculated.getId()).size());

        // Also delete a non-locked run
        payUc.deleteRun(hr, novRun.getId());
        assertTrue(payUc.listRuns(hr).isEmpty());
    }
}
