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
import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayrollPerformanceTest {

    @Test
    void calculating200EmployeesCompletesUnder10Seconds() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), ZoneId.of("Asia/Jakarta"));
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        InMemoryAuditRepository auditRepo = new InMemoryAuditRepository();
        InMemoryEmployeeRepository empRepo = new InMemoryEmployeeRepository();
        InMemoryDepartmentRepository deptRepo = new InMemoryDepartmentRepository(empRepo);
        InMemoryAttendanceRepository attRepo = new InMemoryAttendanceRepository();
        InMemoryAdjustmentRepository adjRepo = new InMemoryAdjustmentRepository();
        InMemoryPayrollRepository payRepo = new InMemoryPayrollRepository();
        InMemoryOpeningBalanceRepository openRepo = new InMemoryOpeningBalanceRepository();
        InMemoryRuleRepository ruleRepo = new InMemoryRuleRepository();

        AuthUseCase auth = new AuthUseCase(userRepo, auditRepo, clock);
        UserAdminUseCase userAdmin = new UserAdminUseCase(userRepo, auditRepo, clock);
        User admin = auth.ensureRootAdmin("admin", "AdminPass123");
        User hr = userAdmin.create(admin, "hr.perf", "HR Perf", Role.HR).user();

        DepartmentUseCase deptUc = new DepartmentUseCase(deptRepo, auditRepo, clock);
        Department dept = deptUc.create(hr, "Produksi");
        EmployeeUseCase empUc = new EmployeeUseCase(empRepo, deptRepo, openRepo, payRepo, userAdmin, auditRepo, clock);
        AttendanceUseCase attUc = new AttendanceUseCase(attRepo, empRepo, payRepo, auditRepo, clock);
        PayrollUseCase payUc = new PayrollUseCase(payRepo, empRepo, deptRepo, attRepo, adjRepo, openRepo, ruleRepo, auditRepo, clock);

        for (int i = 1; i <= 200; i++) {
            String name = "Karyawan " + i;
            String nik = String.format("317123456789%04d", i);
            String rek = String.format("123456%04d", i);
            empUc.create(hr, new EmployeeUseCase.EmployeeDraft(
                    name, dept.getId(), "Operator", EmploymentType.TETAP,
                    LocalDate.of(2025, 1, 1), null, PtkpStatus.K0, true, "1234567890123456",
                    nik, "BCA", rek, name, true, true, true, 1, 8_000_000L + (i * 50_000L),
                    List.of(new EmployeeAllowance(0, 0, "Makan", AllowanceKind.PER_PRESENT_DAY, 40_000L, true)),
                    false, null
            ));
        }

        int wd = AttendanceUseCase.countWeekdays(2026, 12);
        PayrollRun run = payUc.createRun(hr, 2026, 12, wd);
        assertEquals(200, attUc.fillFullPresence(hr, 2026, 12));

        long startNanos = System.nanoTime();
        PayrollRun calculated = payUc.calculate(hr, run.getId(), null);
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;

        assertEquals(RunStatus.CALCULATED, calculated.getStatus());
        assertEquals(200, payUc.listItems(hr, run.getId()).size());
        assertTrue(elapsedMs <= 10_000L, "Perhitungan 200 karyawan memakan waktu " + elapsedMs + " ms");
    }
}
