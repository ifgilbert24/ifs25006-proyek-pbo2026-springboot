package org.delcom.ifs25006springbootpayroll;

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
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ForbiddenException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.BankMismatchWarning;
import org.delcom.ifs25006springbootpayroll.domain.model.BankTransferRow;
import org.delcom.ifs25006springbootpayroll.domain.model.BpjsRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.model.DepartmentSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.PeriodSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.PphRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainEntityTest {

    @Test
    void coversRolePermissionsAndExceptions() {
        assertTrue(Role.ADMIN.can(Permission.MANAGE_USERS));
        assertFalse(Role.ADMIN.can(Permission.APPROVE_PAYROLL));
        assertTrue(Role.HR.can(Permission.EDIT_EMPLOYEES));
        assertFalse(Role.HR.can(Permission.APPROVE_PAYROLL));
        assertTrue(Role.FINANCE.can(Permission.APPROVE_PAYROLL));
        assertFalse(Role.FINANCE.can(Permission.EDIT_EMPLOYEES));
        assertTrue(Role.EMPLOYEE.can(Permission.VIEW_OWN_PAYSLIP));
        assertFalse(Role.EMPLOYEE.can(Permission.VIEW_AUDIT_LOG));

        DomainException ex1 = new EntityNotFoundException("x");
        DomainException ex2 = new ForbiddenException("x");
        DomainException ex3 = new ConflictException("x");
        DomainException ex4 = new InvalidStateException("x");
        DomainException ex5 = new DomainException("x", new RuntimeException("cause")) {};
        assertEquals("x", ex1.getMessage());
        assertEquals("x", ex2.getMessage());
        assertEquals("x", ex3.getMessage());
        assertEquals("x", ex4.getMessage());
        assertNotNull(ex5.getCause());
    }

    @Test
    void coversUserLifecycleAndValidation() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 9, 0);
        User user = new User(1, " Rina ", "hash", " Rina HR ", Role.HR, null, true, false, 0, null, now);
        user.setId(2);
        assertEquals(2, user.getId());
        assertEquals("rina", user.getUsername());
        assertEquals("hash", user.getPasswordHash());
        assertEquals("Rina HR", user.getFullName());
        assertEquals(Role.HR, user.getRole());
        assertEquals(now, user.getCreatedAt());
        assertTrue(user.isActive());
        assertFalse(user.isMustChangePassword());

        assertFalse(user.isLocked(now));
        for (int i = 0; i < 4; i++) {
            assertFalse(user.recordFailedAttempt(now));
        }
        assertTrue(user.recordFailedAttempt(now));
        assertEquals(5, user.getFailedAttempts());
        assertNotNull(user.getLockedUntil());
        assertTrue(user.isLocked(now.plusMinutes(5)));
        assertFalse(user.isLocked(now.plusMinutes(20)));

        user.resetPassword("tempHash");
        assertTrue(user.isMustChangePassword());
        assertEquals(0, user.getFailedAttempts());
        assertNull(user.getLockedUntil());

        user.updateProfile("Rina Baru", "Baru12345");
        assertFalse(user.isMustChangePassword());
        user.updateProfile("Rina Saja", "");
        user.updateProfile("Rina Null", null);
        user.updateAdminFields("Rina Admin", Role.ADMIN, true);
        user.updatePhoto("/uploads/a.png");
        assertEquals("/uploads/a.png", user.getPhotoPath());
        user.deactivate();
        assertFalse(user.isActive());

        assertThrows(ValidationException.class, () -> User.normalizeUsername(null));
        assertThrows(ValidationException.class, () -> User.normalizeUsername("  "));
        assertThrows(ValidationException.class, () -> User.normalizeUsername("ab"));
        assertThrows(ValidationException.class, () -> User.normalizeUsername("a".repeat(101)));
        assertThrows(ValidationException.class, () -> User.normalizeFullName(null));
        assertThrows(ValidationException.class, () -> User.normalizeFullName("  "));
        assertThrows(ValidationException.class, () -> User.normalizeFullName("a".repeat(201)));
    }

    @Test
    void coversDepartmentEmployeeSalaryAllowanceAttendanceAdjustment() {
        Department dept = new Department(1, " Teknologi ");
        dept.setId(3);
        dept.rename("Operasional");
        assertEquals(3, dept.getId());
        assertEquals("Operasional", dept.getName());
        assertThrows(ValidationException.class, () -> new Department(0, null));
        assertThrows(ValidationException.class, () -> new Department(0, " "));
        assertThrows(ValidationException.class, () -> new Department(0, "a".repeat(101)));

        LocalDateTime ts = LocalDateTime.of(2026, 1, 1, 8, 0);
        Employee emp = new Employee(
                1, "EMP-0001", null, "Budi", 3, "Staff", EmploymentType.KONTRAK,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                EmployeeStatus.ACTIVE, PtkpStatus.K0, true, "123456789012345",
                "3171010101900001", "BCA", "12345678", "Budi", true, true, true, 2, 0, ts, ts
        );
        emp.setId(9);
        emp.setEmployeeNo("EMP-0009");
        emp.linkUser(5, ts);
        emp.incrementVersion();
        assertEquals(9, emp.getId());
        assertEquals("EMP-0009", emp.getEmployeeNo());
        assertEquals(5, emp.getUserId());
        assertEquals(1, emp.getVersion());
        assertEquals(ts, emp.getCreatedAt());
        assertEquals(ts, emp.getUpdatedAt());
        assertEquals(3, emp.getDepartmentId());
        assertEquals("Staff", emp.getPositionTitle());
        assertEquals(EmploymentType.KONTRAK, emp.getEmploymentType());
        assertEquals("K/0", emp.getPtkpStatus().label());
        assertEquals("123456789012345", emp.getNpwp());
        assertEquals("3171010101900001", emp.getNik());
        assertEquals("BCA", emp.getBankName());
        assertEquals("12345678", emp.getBankAccountNo());
        assertEquals("Budi", emp.getBankAccountHolder());
        assertEquals(2, emp.getJkkRiskClass());

        emp.update("Budi 2", 3, "Senior", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BNI", "123456789", "Budi 2", true, true, true, 1, ts);
        assertThrows(ValidationException.class, () -> emp.deactivate(null, ts));
        assertThrows(ValidationException.class, () -> emp.deactivate(LocalDate.of(2025, 12, 31), ts));
        emp.deactivate(LocalDate.of(2026, 6, 30), ts);
        assertEquals(EmployeeStatus.INACTIVE, emp.getStatus());

        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, null, 1, "S", EmploymentType.TETAP, LocalDate.now(), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "", 1, "S", EmploymentType.TETAP, LocalDate.now(), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, null, null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1),
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.KONTRAK, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.INACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, true, "123", "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, null,
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "317101010190000A",
                "BCA", "12345678", "B", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 0, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B", true, true, true, 6, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "12345678", "B".repeat(151), true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "123", "Budi", true, true, true, 1, 0, ts, ts));
        assertThrows(ValidationException.class, () -> new Employee(
                0, "E", null, "Budi", 1, "S", EmploymentType.TETAP, LocalDate.of(2026, 1, 1), null,
                EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null, "3171010101900001",
                "BCA", "123456789012345678901", "Budi", true, true, true, 1, 0, ts, ts));

        SalaryRecord sal = new SalaryRecord(1, 9, LocalDate.of(2026, 1, 1), 10_000_000L, " Awal ", 1, ts);
        sal.setId(4);
        assertEquals(4, sal.getId());
        assertEquals(9, sal.getEmployeeId());
        assertEquals(LocalDate.of(2026, 1, 1), sal.getEffectiveFrom());
        assertEquals(10_000_000L, sal.getBasicSalary());
        assertEquals("Awal", sal.getReason());
        assertEquals(1, sal.getCreatedBy());
        assertEquals(ts, sal.getCreatedAt());
        SalaryRecord salNullReason = new SalaryRecord(0, 9, LocalDate.of(2026, 2, 1), 10_000_000L, null, 1, ts);
        assertNull(salNullReason.getReason());
        assertThrows(ValidationException.class, () -> new SalaryRecord(0, 1, null, 100L, null, 1, ts));
        assertThrows(ValidationException.class, () -> new SalaryRecord(0, 1, LocalDate.of(2026, 1, 2), 100L, null, 1, ts));
        assertThrows(ValidationException.class, () -> new SalaryRecord(0, 1, LocalDate.of(2026, 1, 1), 0L, null, 1, ts));
        assertThrows(ValidationException.class, () -> new SalaryRecord(0, 1, LocalDate.of(2026, 1, 1), 2_000_000_000L, null, 1, ts));
        assertThrows(ValidationException.class, () -> new SalaryRecord(0, 1, LocalDate.of(2026, 1, 1), 1000L, "a".repeat(201), 1, ts));

        EmployeeAllowance allow = new EmployeeAllowance(1, 9, " Makan ", AllowanceKind.PER_PRESENT_DAY, 50_000L, true);
        allow.setId(5);
        assertEquals(5, allow.getId());
        assertEquals(9, allow.getEmployeeId());
        assertEquals("Makan", allow.getName());
        assertEquals(AllowanceKind.PER_PRESENT_DAY, allow.getKind());
        assertEquals(50_000L, allow.getAmount());
        assertTrue(allow.isTaxable());
        assertThrows(ValidationException.class, () -> new EmployeeAllowance(0, 1, null, AllowanceKind.FIXED_MONTHLY, 0, true));
        assertThrows(ValidationException.class, () -> new EmployeeAllowance(0, 1, " ", AllowanceKind.FIXED_MONTHLY, 0, true));
        assertThrows(ValidationException.class, () -> new EmployeeAllowance(0, 1, "a".repeat(81), AllowanceKind.FIXED_MONTHLY, 0, true));
        assertThrows(ValidationException.class, () -> new EmployeeAllowance(0, 1, "T", AllowanceKind.FIXED_MONTHLY, -1, true));

        AttendanceRecord att = new AttendanceRecord(1, 9, 2026, 11, 18, 1, 1, 1, new BigDecimal("1.5"), new BigDecimal("2.0"));
        att.setId(6);
        assertEquals(6, att.getId());
        assertEquals(9, att.getEmployeeId());
        assertEquals(2026, att.getPeriodYear());
        assertEquals(11, att.getPeriodMonth());
        assertEquals(18, att.getPresentDays());
        assertEquals(1, att.getSickDays());
        assertEquals(1, att.getLeaveDays());
        assertEquals(1, att.getAbsentDays());
        assertEquals(21, att.totalDays());
        att.update(20, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(20, att.totalDays());
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 0, 1, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 13, 1, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, -1, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, 1, -1, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, 1, 0, -1, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, 1, 0, 0, -1, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, 1, 0, 0, 0, null, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, 1, 0, 0, 0, new BigDecimal("-0.5"), BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> new AttendanceRecord(0, 1, 2026, 1, 1, 0, 0, 0, new BigDecimal("1.3"), BigDecimal.ZERO));

        Adjustment adj = new Adjustment(1, 9, 2026, 11, AdjustmentKind.EARNING, " Bonus ", 500_000L, true, " ok ", 1, ts);
        adj.setId(7);
        assertEquals(7, adj.getId());
        assertEquals(9, adj.getEmployeeId());
        assertEquals(2026, adj.getPeriodYear());
        assertEquals(11, adj.getPeriodMonth());
        assertEquals(AdjustmentKind.EARNING, adj.getKind());
        assertEquals("Bonus", adj.getName());
        assertEquals(500_000L, adj.getAmount());
        assertTrue(adj.isTaxable());
        assertEquals("ok", adj.getNote());
        assertEquals(1, adj.getCreatedBy());
        assertEquals(ts, adj.getCreatedAt());
        adj.update(AdjustmentKind.DEDUCTION, "Kasbon", 100_000L, true, null);
        assertFalse(adj.isTaxable());
        assertNull(adj.getNote());
        assertThrows(ValidationException.class, () -> adj.update(AdjustmentKind.EARNING, null, 100L, true, null));
        assertThrows(ValidationException.class, () -> adj.update(AdjustmentKind.EARNING, " ", 100L, true, null));
        assertThrows(ValidationException.class, () -> adj.update(AdjustmentKind.EARNING, "a".repeat(81), 100L, true, null));
        assertThrows(ValidationException.class, () -> adj.update(AdjustmentKind.EARNING, "Bonus", 0L, true, null));
        assertThrows(ValidationException.class, () -> adj.update(AdjustmentKind.EARNING, "Bonus", 100L, true, "a".repeat(201)));
    }

    @Test
    void coversPayrollRunItemOpeningBalanceAuditAndRecapRow() {
        LocalDateTime ts = LocalDateTime.of(2026, 11, 30, 10, 0);
        PayrollRun run = new PayrollRun(
                1, 2026, 11, RunStatus.DRAFT, 21, 1, null, null, null, null, null, null,
                null, null, 0, 0, 0, 0, 0, 0, ts
        );
        run.setId(8);
        assertEquals(8, run.getId());
        assertEquals(2026, run.getPeriodYear());
        assertEquals(11, run.getPeriodMonth());
        assertEquals(21, run.getWorkingDays());
        assertEquals(1, run.getCreatedBy());
        assertEquals(ts, run.getCreatedAt());
        assertFalse(run.isStale());

        assertThrows(InvalidStateException.class, () -> run.approve(2, ts));
        assertThrows(InvalidStateException.class, () -> run.reject("Alasan valid"));
        assertThrows(InvalidStateException.class, () -> run.markPaid(2, ts));

        run.markCalculated(10, ts, LocalDate.of(2026, 11, 30), 1000, 100, 800, 100, 1200);
        assertFalse(run.isStale());
        assertEquals(ts, run.getCalculatedAt());
        assertEquals(RunStatus.CALCULATED, run.getStatus());
        assertEquals(10, run.getCalculatedBy());
        assertEquals(LocalDate.of(2026, 11, 30), run.getRulesEffectiveDate());
        assertEquals(1000, run.getTotalGross());
        assertEquals(100, run.getTotalDeductions());
        assertEquals(800, run.getTotalNet());
        assertEquals(100, run.getTotalPph21());
        assertEquals(1200, run.getTotalEmployerCost());

        run.markStale();
        assertTrue(run.isStale());
        run.markStale();

        run.markCalculated(10, ts, LocalDate.of(2026, 11, 30), 1000, 100, 800, 100, 1200);
        run.reject("Perlu revisi absensi");
        assertEquals(RunStatus.DRAFT, run.getStatus());

        run.markCalculated(10, ts, LocalDate.of(2026, 11, 30), 1000, 100, 800, 100, 1200);
        assertThrows(ValidationException.class, () -> run.approve(10, ts));
        run.approve(20, ts);
        assertTrue(run.getStatus().isLocked());
        assertEquals(RunStatus.APPROVED, run.getStatus());
        assertEquals(20, run.getApprovedBy());
        assertEquals(ts, run.getApprovedAt());
        run.reject("Ditolak setelah disetujui");
        assertEquals(RunStatus.DRAFT, run.getStatus());

        run.markCalculated(10, ts, LocalDate.of(2026, 11, 30), 1000, 100, 800, 100, 1200);
        run.approve(20, ts);

        assertThrows(ValidationException.class, () -> run.reject(null));
        assertThrows(ValidationException.class, () -> run.reject("abc"));
        assertThrows(ValidationException.class, () -> run.reject("x".repeat(301)));
        run.reject("Perlu koreksi lembur");
        assertEquals(RunStatus.DRAFT, run.getStatus());
        assertEquals("Perlu koreksi lembur", run.getRejectReason());
        assertFalse(run.isStale());

        run.markCalculated(10, ts, LocalDate.of(2026, 11, 30), 1000, 100, 800, 100, 1200);
        run.approve(20, ts);
        run.markPaid(20, ts);
        assertEquals(RunStatus.PAID, run.getStatus());
        assertEquals(20, run.getPaidBy());
        assertEquals(ts, run.getPaidAt());
        run.incrementVersion();
        assertEquals(1, run.getVersion());

        assertThrows(InvalidStateException.class, () -> run.markCalculated(10, ts, LocalDate.now(), 0, 0, 0, 0, 0));
        assertThrows(InvalidStateException.class, () -> run.reject("Alasan valid"));

        assertThrows(ValidationException.class, () -> new PayrollRun(0, 2026, 0, RunStatus.DRAFT, 20, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, ts));
        assertThrows(ValidationException.class, () -> new PayrollRun(0, 2026, 13, RunStatus.DRAFT, 20, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, ts));
        assertThrows(ValidationException.class, () -> new PayrollRun(0, 2026, 1, RunStatus.DRAFT, 0, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, ts));
        assertThrows(ValidationException.class, () -> new PayrollRun(0, 2026, 1, RunStatus.DRAFT, 32, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, ts));

        PayrollLine line = new PayrollLine(LineKind.EARNING, LineCode.BASIC, "Gaji", 5000, true);
        PayrollItem item = new PayrollItem(
                1, 8, 9, "EMP-0009", "Budi", "Ops", "Staff", PtkpStatus.TK0, true,
                "BCA", "12345678", "Budi", 5000, 5000, 0, 0, 5000, 5000, TaxMethod.TER, List.of(line)
        );
        item.setId(11);
        item.setRunId(12);
        assertEquals(11, item.getId());
        assertEquals(12, item.getRunId());
        assertEquals(9, item.getEmployeeId());
        assertEquals("EMP-0009", item.getEmployeeNo());
        assertEquals("Budi", item.getEmployeeName());
        assertEquals("Ops", item.getDepartmentName());
        assertEquals("Staff", item.getPositionTitle());
        assertEquals(PtkpStatus.TK0, item.getPtkpStatus());
        assertTrue(item.isHasNpwp());
        assertEquals("BCA", item.getBankName());
        assertEquals("12345678", item.getBankAccountNo());
        assertEquals("Budi", item.getBankAccountHolder());
        assertEquals(5000, item.getBasicSalary());

        OpeningBalance ob = new OpeningBalance(1, 9, 2026, 6, 60_000_000L, 1_800_000L, 1_500_000L);
        ob.setId(3);
        assertEquals(3, ob.getId());
        assertEquals(9, ob.getEmployeeId());
        assertEquals(2026, ob.getYear());
        assertEquals(6, ob.getMonthsCovered());
        assertEquals(60_000_000L, ob.getGrossIncome());
        assertEquals(1_800_000L, ob.getEmployeeJhtJp());
        assertEquals(1_500_000L, ob.getPph21Paid());
        assertThrows(ValidationException.class, () -> new OpeningBalance(0, 1, 2026, -1, 0, 0, 0));
        assertThrows(ValidationException.class, () -> new OpeningBalance(0, 1, 2026, 12, 0, 0, 0));
        assertThrows(ValidationException.class, () -> new OpeningBalance(0, 1, 2026, 1, -1, 0, 0));
        assertThrows(ValidationException.class, () -> new OpeningBalance(0, 1, 2026, 1, 0, -1, 0));
        assertThrows(ValidationException.class, () -> new OpeningBalance(0, 1, 2026, 1, 0, 0, -1));

        assertNull(AuditLog.truncateDetail(null));
        assertEquals("abc", AuditLog.truncateDetail(" abc "));
        assertEquals(500, AuditLog.truncateDetail("x".repeat(600)).length());
        assertNotNull(AuditAction.RUN_PAID);

        AuditLog log = new AuditLog(1, 1, "Admin", AuditAction.RUN_PAID, "PayrollRun", "8", "ok", ts);
        assertEquals(1, log.id());

        BpjsRecapRow row = new BpjsRecapRow("E1", "Budi", 1, 4, 2, 3, 1, 2, 1, 1);
        assertEquals(4, row.totalEmployee());
        assertEquals(11, row.totalEmployer());

        assertNotNull(new RuleEntry("CODE", "1", LocalDate.now(), "note"));
        assertNotNull(new ReadinessIssue(Severity.ERROR, 1, "Budi", "msg", "/employees/1"));
        assertNotNull(new EmployeeFilter("q", 1, EmployeeStatus.ACTIVE));
        assertNotNull(new AuditFilter(LocalDate.now(), LocalDate.now(), "adm", AuditAction.RUN_PAID));
        assertNotNull(new PeriodSummary(2026, 11, RunStatus.PAID, 1, 1, 0, 0, 1, 1));
        assertNotNull(new DepartmentSummary("IT", 1, 1, 0, 0, 1, 1));
        assertNotNull(new PphRecapRow("E1", "Budi", "TK/0", true, TaxMethod.TER, 1, 0));
        assertNotNull(new BankTransferRow("E1", "Budi", "BCA", "12345678", 1, "Gaji"));
        assertNotNull(new YtdSummary(2026, 1, 1, 0, 0, 1));
        assertNotNull(new BankMismatchWarning("E1", "Budi", "BCA 1", "BNI 2"));
    }
}
