package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAiFeedbackRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAuditRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcPayrollRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcRuleRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.RuleSeed;
import org.delcom.ifs25006springbootpayroll.adapter.repository.SchemaInitializer;
import org.delcom.ifs25006springbootpayroll.adapter.security.FieldCipher;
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
import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcRepositoryTest {

    private DataSource ds;
    private FieldCipher cipher;
    private final LocalDateTime now = LocalDateTime.of(2026, 11, 1, 9, 0);

    @BeforeEach
    void setup() {
        JdbcDataSource h2 = new JdbcDataSource();
        h2.setURL("jdbc:h2:mem:jdbc_test_" + UUID.randomUUID() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=VALUE,YEAR;DB_CLOSE_DELAY=-1");
        h2.setUser("sa");
        h2.setPassword("");
        this.ds = h2;
        this.cipher = new FieldCipher("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
        SchemaInitializer.initialize(ds);
        RuleSeed.seedIfEmpty(ds);
        RuleSeed.seedIfEmpty(ds);
    }

    @Test
    void exercisesFullCrudEncryptionTransactionsAndOptimisticLocking() throws Exception {
        JdbcUserRepository userRepo = new JdbcUserRepository(ds);
        User admin = userRepo.save(new User(0, "admin", "hash", "Admin", Role.ADMIN, null, true, false, 0, null, now));
        User hr = userRepo.save(new User(0, "rina", "hash", "Rina", Role.HR, "/uploads/p.png", true, true, 1, now.plusMinutes(5), now));
        hr.updateAdminFields("Rina Updated", Role.HR, true);
        userRepo.save(hr);
        assertTrue(userRepo.findById(null).isEmpty());
        assertTrue(userRepo.findById(99999).isEmpty());
        assertTrue(userRepo.findById(hr.getId()).isPresent());
        assertTrue(userRepo.findByUsername("ADMIN").isPresent());
        assertTrue(userRepo.findByUsername("tidakada").isEmpty());
        assertEquals(1, userRepo.countActiveByRole(Role.ADMIN));
        assertEquals(2, userRepo.findBy(User::isActive).size());
        assertFalse(userRepo.deleteById(null));
        assertFalse(userRepo.deleteById(99999));

        JdbcDepartmentRepository deptRepo = new JdbcDepartmentRepository(ds);
        Department dept = deptRepo.save(new Department(0, "Teknologi"));
        dept.rename("Teknologi Informasi");
        deptRepo.save(dept);
        assertTrue(deptRepo.findById(null).isEmpty());
        assertTrue(deptRepo.findById(99999).isEmpty());
        assertTrue(deptRepo.findById(dept.getId()).isPresent());
        assertTrue(deptRepo.findByNameIgnoreCase("teknologi informasi").isPresent());
        assertTrue(deptRepo.findByNameIgnoreCase("kosong").isEmpty());
        assertEquals(1, deptRepo.findBy(d -> true).size());
        assertFalse(deptRepo.deleteById(null));
        assertFalse(deptRepo.deleteById(99999));

        JdbcEmployeeRepository empRepo = new JdbcEmployeeRepository(ds, cipher);
        Employee e = new Employee(
                0, empRepo.nextEmployeeNo(), hr.getId(), "Sari Dewi", dept.getId(), "Staff",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, true, "1234567890123456", "3171010101900001", "BCA", "1234567890",
                "Sari Dewi", true, true, true, 1, 0, now, now
        );
        Employee savedEmp = empRepo.createWithInitialSalary(
                e,
                new SalaryRecord(0, 0, LocalDate.of(2025, 1, 1), 10_000_000L, "Awal", admin.getId(), now),
                List.of(new EmployeeAllowance(0, 0, "Makan", AllowanceKind.PER_PRESENT_DAY, 50_000L, true))
        );
        Employee directEmp = empRepo.save(new Employee(
                0, empRepo.nextEmployeeNo(), null, "Direct Emp", dept.getId(), "Staff",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900002", "BCA", "1234567891",
                "Direct Emp", true, true, true, 1, 0, now, now
        ));
        assertTrue(empRepo.deleteById(directEmp.getId()));
        assertFalse(empRepo.deleteById(null));
        assertFalse(empRepo.deleteById(99999));

        assertEquals("EMP-0002", empRepo.nextEmployeeNo());
        assertEquals(1, deptRepo.countEmployees(dept.getId()));
        assertTrue(empRepo.findById(null).isEmpty());
        assertTrue(empRepo.findById(99999).isEmpty());
        assertTrue(empRepo.findByUserId(hr.getId()).isPresent());
        assertTrue(empRepo.findByUserId(99999).isEmpty());
        assertEquals(1, empRepo.findBy(x -> true).size());
        assertEquals(1, empRepo.findAllowances(savedEmp.getId()).size());

        // Verifikasi kolom sensitif terenkripsi di database
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT nik, npwp, bank_account_no FROM employees WHERE id = ?")) {
            ps.setInt(1, savedEmp.getId());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertTrue(rs.getString("nik").startsWith("enc1:"));
                assertTrue(rs.getString("npwp").startsWith("enc1:"));
                assertTrue(rs.getString("bank_account_no").startsWith("enc1:"));
            }
        }
        assertEquals("3171010101900001", empRepo.findById(savedEmp.getId()).orElseThrow().getNik());

        savedEmp.update("Sari Dewi Baru", dept.getId(), "Lead", EmploymentType.KONTRAK, LocalDate.of(2025, 1, 1),
                LocalDate.of(2026, 12, 31), EmployeeStatus.ACTIVE, PtkpStatus.K0, false, null,
                "3171010101900001", "BNI", "87654321", "Sari", true, true, true, 2, now);
        empRepo.save(savedEmp);
        Employee staleEmp = new Employee(
                savedEmp.getId(), savedEmp.getEmployeeNo(), null, "Stale", dept.getId(), "Lead",
                EmploymentType.TETAP, LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE,
                PtkpStatus.TK0, false, null, "3171010101900001", "BCA", "12345678", "Budi",
                true, true, true, 1, 0, now, now
        );
        assertThrows(ConflictException.class, () -> empRepo.save(staleEmp));

        empRepo.saveSalaryRecord(new SalaryRecord(0, savedEmp.getId(), LocalDate.of(2026, 6, 1), 12_000_000L, "Naik", admin.getId(), now));
        assertEquals(2, empRepo.findSalaryHistory(savedEmp.getId()).size());
        assertEquals(12_000_000L, empRepo.findEffectiveSalary(savedEmp.getId(), LocalDate.of(2026, 11, 30)).orElseThrow().getBasicSalary());
        assertTrue(empRepo.findEffectiveSalary(savedEmp.getId(), LocalDate.of(2024, 12, 31)).isEmpty());

        empRepo.replaceAllowances(savedEmp.getId(), List.of());
        assertTrue(empRepo.findAllowances(savedEmp.getId()).isEmpty());
        assertEquals(1, empRepo.search(null, 0, 10).size());
        assertEquals(1, empRepo.search(new EmployeeFilter(null, null, null), 0, 10).size());
        assertEquals(1, empRepo.count(new EmployeeFilter("sari", dept.getId(), EmployeeStatus.ACTIVE)));
        assertEquals(0, empRepo.count(new EmployeeFilter("   ", null, EmployeeStatus.INACTIVE)));

        JdbcAttendanceRepository attRepo = new JdbcAttendanceRepository(ds);
        AttendanceRecord att = attRepo.save(new AttendanceRecord(0, savedEmp.getId(), 2026, 11, 20, 1, 0, 0, new BigDecimal("1.5"), BigDecimal.ZERO));
        att.update(21, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        attRepo.save(att);
        assertTrue(attRepo.findById(null).isEmpty());
        assertTrue(attRepo.findById(99999).isEmpty());
        assertTrue(attRepo.findById(att.getId()).isPresent());
        assertTrue(attRepo.findByEmployeeAndPeriod(savedEmp.getId(), 2026, 11).isPresent());
        assertTrue(attRepo.findByEmployeeAndPeriod(savedEmp.getId(), 2025, 11).isEmpty());
        assertEquals(1, attRepo.findByPeriod(2026, 11).size());
        assertEquals(1, attRepo.findBy(a -> true).size());
        assertFalse(attRepo.deleteById(null));
        assertFalse(attRepo.deleteById(99999));

        JdbcAdjustmentRepository adjRepo = new JdbcAdjustmentRepository(ds);
        Adjustment adj = adjRepo.save(new Adjustment(0, savedEmp.getId(), 2026, 11, AdjustmentKind.EARNING, "Bonus", 1_000_000L, true, "OK", admin.getId(), now));
        adj.update(AdjustmentKind.DEDUCTION, "Kasbon", 200_000L, false, null);
        adjRepo.save(adj);
        assertTrue(adjRepo.findById(null).isEmpty());
        assertTrue(adjRepo.findById(99999).isEmpty());
        assertTrue(adjRepo.findById(adj.getId()).isPresent());
        assertEquals(1, adjRepo.findByPeriod(2026, 11).size());
        assertEquals(1, adjRepo.findByEmployeeAndPeriod(savedEmp.getId(), 2026, 11).size());
        assertEquals(1, adjRepo.findBy(a -> true).size());
        assertFalse(adjRepo.deleteById(null));
        assertFalse(adjRepo.deleteById(99999));

        JdbcOpeningBalanceRepository obRepo = new JdbcOpeningBalanceRepository(ds);
        OpeningBalance ob = obRepo.save(new OpeningBalance(0, savedEmp.getId(), 2026, 5, 50_000_000L, 1_500_000L, 1_000_000L));
        obRepo.save(new OpeningBalance(ob.getId(), savedEmp.getId(), 2026, 6, 60_000_000L, 1_800_000L, 1_200_000L));
        assertTrue(obRepo.findById(null).isEmpty());
        assertTrue(obRepo.findById(99999).isEmpty());
        assertTrue(obRepo.findById(ob.getId()).isPresent());
        assertTrue(obRepo.findByEmployeeAndYear(savedEmp.getId(), 2026).isPresent());
        assertTrue(obRepo.findByEmployeeAndYear(savedEmp.getId(), 2025).isEmpty());
        assertEquals(1, obRepo.findBy(o -> true).size());
        assertFalse(obRepo.deleteById(null));
        assertFalse(obRepo.deleteById(99999));

        JdbcPayrollRepository payRepo = new JdbcPayrollRepository(ds, cipher);
        PayrollRun run = payRepo.save(new PayrollRun(0, 2026, 10, RunStatus.DRAFT, 22, hr.getId(), null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, now));
        assertTrue(payRepo.findById(null).isEmpty());
        assertTrue(payRepo.findById(99999).isEmpty());
        assertTrue(payRepo.findById(run.getId()).isPresent());
        assertTrue(payRepo.findByPeriod(2026, 10).isPresent());
        assertTrue(payRepo.findByPeriod(2026, 9).isEmpty());
        assertTrue(payRepo.findLastApprovedOrPaidRun().isEmpty());
        assertEquals(1, payRepo.findAll().size());
        assertEquals(1, payRepo.findBy(r -> true).size());
        run.markCalculated(hr.getId(), now, LocalDate.of(2026, 10, 31), 12_000_000L, 400_000L, 11_300_000L, 300_000L, 12_700_000L);
        PayrollItem item = new PayrollItem(
                0, 0, savedEmp.getId(), savedEmp.getEmployeeNo(), savedEmp.getFullName(),
                dept.getName(), savedEmp.getPositionTitle(), PtkpStatus.K0, false,
                "BNI", "87654321", "Sari", 12_000_000L, 12_000_000L, 400_000L, 300_000L, 11_300_000L, 12_700_000L,
                TaxMethod.TER, List.of(
                new PayrollLine(LineKind.EARNING, LineCode.BASIC, "Gaji Pokok", 12_000_000L, true),
                new PayrollLine(LineKind.EARNING, LineCode.ADJ_EARNING, "Reimburse", 100_000L, false),
                new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_KES_ER, "BPJS Kes ER", 480_000L, true),
                new PayrollLine(LineKind.EMPLOYER_CONTRIBUTION, LineCode.BPJS_JHT_ER, "BPJS JHT ER", 444_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.ABSENCE, "Alpha", 100_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_KES_EMP, "BPJS Kes Emp", 120_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_JHT_EMP, "BPJS JHT Emp", 240_000L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.BPJS_JP_EMP, "BPJS JP Emp", 110_863L, false),
                new PayrollLine(LineKind.DEDUCTION, LineCode.ADJ_DEDUCTION, "Kasbon", 50_000L, false),
                new PayrollLine(LineKind.TAX, LineCode.PPH21, "PPh 21", 300_000L, false)
        ));
        run = payRepo.saveCalculatedRun(run, List.of(item));
        assertEquals(0L, payRepo.findYtd(savedEmp.getId(), 2026, 12).prevPph21Paid());

        run.approve(admin.getId(), now);
        run = payRepo.save(run);
        YtdFigures ytd = payRepo.findYtd(savedEmp.getId(), 2026, 12);
        assertEquals(12_380_000L, ytd.prevTaxableGross());
        assertEquals(350_863L, ytd.prevEmployeeJhtJp());
        assertEquals(300_000L, ytd.prevPph21Paid());
        assertTrue(payRepo.findLastApprovedOrPaidRun().isPresent());

        run.markPaid(admin.getId(), now);
        run = payRepo.save(run);
        List<PayrollItem> paidItems = payRepo.findPaidItemsByEmployeeId(savedEmp.getId());
        assertEquals(1, paidItems.size());
        assertEquals("87654321", paidItems.getFirst().getBankAccountNo());
        assertTrue(payRepo.findItemById(paidItems.getFirst().getId()).isPresent());
        assertTrue(payRepo.findItemById(99999).isEmpty());
        assertEquals(1, payRepo.findItemsByRunId(run.getId()).size());

        PayrollRun staleRun = new PayrollRun(run.getId(), 2026, 10, RunStatus.PAID, 22, hr.getId(), hr.getId(), now, admin.getId(), now, admin.getId(), now, null, null, 0, 0, 0, 0, 0, 0, now);
        assertThrows(ConflictException.class, () -> payRepo.save(staleRun));
        assertFalse(payRepo.deleteById(null));
        assertFalse(payRepo.deleteById(99999));

        JdbcRuleRepository ruleRepo = new JdbcRuleRepository(ds);
        assertEquals(11_086_300L, ruleRepo.loadRules(LocalDate.of(2026, 11, 30)).bpjsJpCap());
        assertEquals(10_547_400L, ruleRepo.loadRules(LocalDate.of(2026, 1, 31)).bpjsJpCap());
        assertEquals(44, ruleRepo.findTerRates("A", LocalDate.of(2026, 11, 30)).size());
        assertEquals(41, ruleRepo.findTerRates("C", LocalDate.of(2026, 11, 30)).size());
        ruleRepo.saveRuleVersion(new RuleEntry("MINIMUM_WAGE", "5600000", LocalDate.of(2026, 1, 1), "UMP 2026"));
        assertEquals(5_600_000L, ruleRepo.loadRules(LocalDate.of(2026, 11, 30)).minimumWage());
        assertThrows(IllegalStateException.class, () -> ruleRepo.loadRules(LocalDate.of(2010, 1, 1)));

        JdbcAuditRepository auditRepo = new JdbcAuditRepository(ds);
        AuditLog log = auditRepo.append(new AuditLog(0, admin.getId(), "Admin", AuditAction.RUN_PAID, "PayrollRun", "1", "ok", now));
        assertTrue(log.id() > 0);
        assertEquals(1, auditRepo.count(null));
        assertEquals(1, auditRepo.search(new AuditFilter(null, null, null, null), 0, 10).size());
        assertEquals(1, auditRepo.search(new AuditFilter(now.toLocalDate(), now.toLocalDate(), "adm", AuditAction.RUN_PAID), 0, 10).size());
        assertEquals(0, auditRepo.count(new AuditFilter(null, null, "   ", AuditAction.RUN_REJECTED)));

        JdbcAiFeedbackRepository fbRepo = new JdbcAiFeedbackRepository(ds);
        AiFeedback fb1 = fbRepo.save(new AiFeedback(0, admin.getId(), "copilot", true, null, now));
        AiFeedback fb2 = fbRepo.save(new AiFeedback(0, hr.getId(), "risk", false, "x".repeat(320), now.plusMinutes(1)));
        assertTrue(fb1.id() > 0);
        assertEquals(300, fb2.reason().length());
        assertEquals(1, fbRepo.findRecent(1).size());
        assertEquals(1, fbRepo.countHelpful(true));
        assertEquals(1, fbRepo.countHelpful(false));

        assertTrue(payRepo.deleteById(run.getId()));
        assertTrue(obRepo.deleteById(ob.getId()));
        assertTrue(adjRepo.deleteById(adj.getId()));
        assertTrue(attRepo.deleteById(att.getId()));
        try (Connection conn = ds.getConnection()) {
            conn.createStatement().execute("DELETE FROM salary_history");
        }
        assertTrue(empRepo.deleteById(savedEmp.getId()));
        assertTrue(deptRepo.deleteById(dept.getId()));
        assertTrue(userRepo.deleteById(hr.getId()));
    }

    @Test
    void wrapsSqlFailuresInIllegalStateException() throws Exception {
        DataSource broken = mock(DataSource.class);
        when(broken.getConnection()).thenThrow(new SQLException("Koneksi putus"));

        assertThrows(IllegalStateException.class, () -> SchemaInitializer.initialize(broken));
        assertThrows(IllegalStateException.class, () -> RuleSeed.seedIfEmpty(broken));

        JdbcUserRepository ur = new JdbcUserRepository(broken);
        User u = new User(0, "admin1", "h", "Admin Satu", Role.ADMIN, null, true, false, 0, null, now);
        assertThrows(IllegalStateException.class, () -> ur.save(u));
        u.setId(1);
        assertThrows(IllegalStateException.class, () -> ur.save(u));
        assertThrows(IllegalStateException.class, () -> ur.findById(1));
        assertThrows(IllegalStateException.class, () -> ur.findByUsername("admin1"));
        assertThrows(IllegalStateException.class, () -> ur.countActiveByRole(Role.ADMIN));
        assertThrows(IllegalStateException.class, ur::findAll);
        assertThrows(IllegalStateException.class, () -> ur.deleteById(1));

        JdbcDepartmentRepository dr = new JdbcDepartmentRepository(broken);
        Department d = new Department(0, "IT");
        assertThrows(IllegalStateException.class, () -> dr.save(d));
        d.setId(1);
        assertThrows(IllegalStateException.class, () -> dr.save(d));
        assertThrows(IllegalStateException.class, () -> dr.findById(1));
        assertThrows(IllegalStateException.class, () -> dr.findByNameIgnoreCase("IT"));
        assertThrows(IllegalStateException.class, () -> dr.countEmployees(1));
        assertThrows(IllegalStateException.class, dr::findAll);
        assertThrows(IllegalStateException.class, () -> dr.deleteById(1));

        JdbcEmployeeRepository er = new JdbcEmployeeRepository(broken, cipher);
        Employee emp = new Employee(0, "EMP-0001", null, "Budi", 1, "Staff", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE, PtkpStatus.TK0, false, null,
                "3171010101900001", "BCA", "12345678", "Budi", true, true, true, 1, 0, now, now);
        SalaryRecord sal = new SalaryRecord(0, 1, LocalDate.of(2025, 1, 1), 5_000_000L, null, 1, now);
        assertThrows(IllegalStateException.class, () -> er.save(emp));
        emp.setId(1);
        assertThrows(IllegalStateException.class, () -> er.save(emp));
        assertThrows(IllegalStateException.class, () -> er.createWithInitialSalary(emp, sal, List.of()));
        assertThrows(IllegalStateException.class, () -> er.findById(1));
        assertThrows(IllegalStateException.class, () -> er.findByUserId(1));
        assertThrows(IllegalStateException.class, () -> er.search(null, 0, 10));
        assertThrows(IllegalStateException.class, () -> er.count(null));
        assertThrows(IllegalStateException.class, er::nextEmployeeNo);
        assertThrows(IllegalStateException.class, () -> er.saveSalaryRecord(sal));
        assertThrows(IllegalStateException.class, () -> er.findSalaryHistory(1));
        assertThrows(IllegalStateException.class, () -> er.findEffectiveSalary(1, LocalDate.now()));
        assertThrows(IllegalStateException.class, () -> er.findAllowances(1));
        assertThrows(IllegalStateException.class, () -> er.replaceAllowances(1, List.of()));
        assertThrows(IllegalStateException.class, er::findAll);
        assertThrows(IllegalStateException.class, () -> er.deleteById(1));

        JdbcAttendanceRepository atr = new JdbcAttendanceRepository(broken);
        AttendanceRecord att = new AttendanceRecord(0, 1, 2026, 1, 20, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        assertThrows(IllegalStateException.class, () -> atr.save(att));
        att.setId(1);
        assertThrows(IllegalStateException.class, () -> atr.save(att));
        assertThrows(IllegalStateException.class, () -> atr.findById(1));
        assertThrows(IllegalStateException.class, () -> atr.findByEmployeeAndPeriod(1, 2026, 1));
        assertThrows(IllegalStateException.class, () -> atr.findByPeriod(2026, 1));
        assertThrows(IllegalStateException.class, atr::findAll);
        assertThrows(IllegalStateException.class, () -> atr.deleteById(1));

        JdbcAdjustmentRepository adjr = new JdbcAdjustmentRepository(broken);
        Adjustment adj = new Adjustment(0, 1, 2026, 1, AdjustmentKind.EARNING, "Bonus", 1000L, true, null, 1, now);
        assertThrows(IllegalStateException.class, () -> adjr.save(adj));
        adj.setId(1);
        assertThrows(IllegalStateException.class, () -> adjr.save(adj));
        assertThrows(IllegalStateException.class, () -> adjr.findById(1));
        assertThrows(IllegalStateException.class, () -> adjr.findByPeriod(2026, 1));
        assertThrows(IllegalStateException.class, () -> adjr.findByEmployeeAndPeriod(1, 2026, 1));
        assertThrows(IllegalStateException.class, adjr::findAll);
        assertThrows(IllegalStateException.class, () -> adjr.deleteById(1));

        JdbcOpeningBalanceRepository obr = new JdbcOpeningBalanceRepository(broken);
        OpeningBalance ob = new OpeningBalance(0, 1, 2026, 1, 100, 10, 5);
        assertThrows(IllegalStateException.class, () -> obr.save(ob));
        ob.setId(1);
        assertThrows(IllegalStateException.class, () -> obr.save(ob));
        assertThrows(IllegalStateException.class, () -> obr.findById(1));
        assertThrows(IllegalStateException.class, () -> obr.findByEmployeeAndYear(1, 2026));
        assertThrows(IllegalStateException.class, obr::findAll);
        assertThrows(IllegalStateException.class, () -> obr.deleteById(1));

        JdbcPayrollRepository pr = new JdbcPayrollRepository(broken, cipher);
        PayrollRun run = new PayrollRun(0, 2026, 1, RunStatus.DRAFT, 20, 1, null, null, null, null, null, null, null, null, 0, 0, 0, 0, 0, 0, now);
        assertThrows(IllegalStateException.class, () -> pr.save(run));
        run.setId(1);
        assertThrows(IllegalStateException.class, () -> pr.save(run));
        assertThrows(IllegalStateException.class, () -> pr.saveCalculatedRun(run, List.of()));
        assertThrows(IllegalStateException.class, () -> pr.findById(1));
        assertThrows(IllegalStateException.class, () -> pr.findByPeriod(2026, 1));
        assertThrows(IllegalStateException.class, pr::findAll);
        assertThrows(IllegalStateException.class, () -> pr.deleteById(1));
        assertThrows(IllegalStateException.class, () -> pr.findItemsByRunId(1));
        assertThrows(IllegalStateException.class, () -> pr.findItemById(1));
        assertThrows(IllegalStateException.class, () -> pr.findPaidItemsByEmployeeId(1));
        assertThrows(IllegalStateException.class, () -> pr.findYtd(1, 2026, 2));
        assertThrows(IllegalStateException.class, pr::findLastApprovedOrPaidRun);

        JdbcRuleRepository rr = new JdbcRuleRepository(broken);
        assertThrows(IllegalStateException.class, () -> rr.loadRules(LocalDate.now()));
        assertThrows(IllegalStateException.class, rr::findAllRules);
        assertThrows(IllegalStateException.class, () -> rr.findTerRates("A", LocalDate.now()));
        assertThrows(IllegalStateException.class, () -> rr.saveRuleVersion(new RuleEntry("A", "1", LocalDate.now(), null)));

        // Koneksi pertama berhasil untuk findAllRules(), lalu koneksi kedua gagal pada query TER
        DataSource halfBroken = mock(DataSource.class);
        when(halfBroken.getConnection()).thenReturn(ds.getConnection()).thenThrow(new SQLException("TER gagal"));
        assertThrows(IllegalStateException.class, () -> new JdbcRuleRepository(halfBroken).loadRules(LocalDate.of(2026, 11, 30)));

        JdbcAuditRepository ar = new JdbcAuditRepository(broken);
        AuditLog al = new AuditLog(0, 1, "A", AuditAction.RUN_PAID, "Run", "1", "d", now);
        assertThrows(IllegalStateException.class, () -> ar.append(al));
        assertThrows(IllegalStateException.class, () -> ar.search(null, 0, 10));
        assertThrows(IllegalStateException.class, () -> ar.count(null));

        JdbcAiFeedbackRepository fbr = new JdbcAiFeedbackRepository(broken);
        AiFeedback fb = new AiFeedback(0, 1, "copilot", true, "ok", now);
        assertThrows(IllegalStateException.class, () -> fbr.save(fb));
        assertThrows(IllegalStateException.class, () -> fbr.findRecent(10));
        assertThrows(IllegalStateException.class, () -> fbr.countHelpful(true));

        Connection failingTxConn = mock(Connection.class);
        doReturn(failingTxConn).when(broken).getConnection();
        when(failingTxConn.prepareStatement(anyString())).thenThrow(new SQLException("TX fail"));
        when(failingTxConn.prepareStatement(anyString(), anyInt())).thenThrow(new SQLException("TX fail"));
        when(failingTxConn.createStatement()).thenThrow(new SQLException("TX fail"));
        assertThrows(IllegalStateException.class, () -> RuleSeed.seedIfEmpty(broken));
        assertThrows(IllegalStateException.class, () -> er.createWithInitialSalary(emp, sal, List.of()));
        assertThrows(IllegalStateException.class, () -> er.replaceAllowances(1, List.of()));
        assertThrows(IllegalStateException.class, () -> pr.saveCalculatedRun(run, List.of()));
        assertThrows(IllegalStateException.class, () -> rr.saveRuleVersion(new RuleEntry("A", "1", LocalDate.now(), null)));
    }
}
