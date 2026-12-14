package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Manajemen data karyawan, riwayat gaji pokok effective-dated, tunjangan, saldo awal, dan akses data sensitif.
 */
public class EmployeeUseCase {

    public record EmployeeDraft(
            String fullName,
            int departmentId,
            String positionTitle,
            EmploymentType employmentType,
            LocalDate joinDate,
            LocalDate endDate,
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            String npwp,
            String nik,
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            boolean bpjsKesehatan,
            boolean bpjsJht,
            boolean bpjsJp,
            int jkkRiskClass,
            long initialBasicSalary,
            List<EmployeeAllowance> allowances,
            boolean createAccount,
            String accountUsername
    ) {
    }

    public record EmployeeUpdateCommand(
            String fullName,
            int departmentId,
            String positionTitle,
            EmploymentType employmentType,
            LocalDate joinDate,
            LocalDate endDate,
            EmployeeStatus status,
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            String npwp,
            String nik,
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            boolean bpjsKesehatan,
            boolean bpjsJht,
            boolean bpjsJp,
            int jkkRiskClass,
            int version
    ) {
    }

    public record CreatedEmployee(Employee employee, String temporaryPassword) {
    }

    public record EmployeeDetail(Employee employee, boolean canRevealSensitive) {
    }

    public record SensitiveFields(String nik, String npwp, String bankAccountNo) {
    }

    private final IEmployeeRepository employeeRepository;
    private final IDepartmentRepository departmentRepository;
    private final IOpeningBalanceRepository openingBalanceRepository;
    private final IPayrollRepository payrollRepository;
    private final UserAdminUseCase userAdminUseCase;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public EmployeeUseCase(
            IEmployeeRepository employeeRepository,
            IDepartmentRepository departmentRepository,
            IOpeningBalanceRepository openingBalanceRepository,
            IPayrollRepository payrollRepository,
            UserAdminUseCase userAdminUseCase,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.openingBalanceRepository = openingBalanceRepository;
        this.payrollRepository = payrollRepository;
        this.userAdminUseCase = userAdminUseCase;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public CreatedEmployee create(User actor, EmployeeDraft draft) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        requireDepartment(draft.departmentId());
        Integer userId = null;
        String tempPassword = null;
        if (draft.createAccount()) {
            UserAdminUseCase.CreatedUser createdUser = userAdminUseCase.create(
                    actor, draft.accountUsername(), draft.fullName(), Role.EMPLOYEE
            );
            userId = createdUser.user().getId();
            tempPassword = createdUser.temporaryPassword();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Employee employee = new Employee(
                0,
                employeeRepository.nextEmployeeNo(),
                userId,
                draft.fullName(),
                draft.departmentId(),
                draft.positionTitle(),
                draft.employmentType(),
                draft.joinDate(),
                draft.endDate(),
                EmployeeStatus.ACTIVE,
                draft.ptkpStatus(),
                draft.hasNpwp(),
                draft.npwp(),
                draft.nik(),
                draft.bankName(),
                draft.bankAccountNo(),
                draft.bankAccountHolder(),
                draft.bpjsKesehatan(),
                draft.bpjsJht(),
                draft.bpjsJp(),
                draft.jkkRiskClass(),
                0,
                now,
                now
        );
        SalaryRecord initialSalary = new SalaryRecord(
                0,
                0,
                draft.joinDate().withDayOfMonth(1),
                draft.initialBasicSalary(),
                "Gaji awal masuk",
                actor.getId(),
                now
        );
        Employee saved = employeeRepository.createWithInitialSalary(employee, initialSalary, draft.allowances());
        markAllCalculatedRunsStale(actor);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.EMPLOYEE_CREATED,
                "Employee", String.valueOf(saved.getId()),
                "Menambahkan karyawan " + saved.getEmployeeNo());
        return new CreatedEmployee(saved, tempPassword);
    }

    public Employee update(User actor, int employeeId, EmployeeUpdateCommand cmd) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        requireDepartment(cmd.departmentId());
        Employee existing = findEmployeeOrThrow(employeeId);
        if (existing.getVersion() != cmd.version()) {
            throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
        }
        existing.update(
                cmd.fullName(),
                cmd.departmentId(),
                cmd.positionTitle(),
                cmd.employmentType(),
                cmd.joinDate(),
                cmd.endDate(),
                cmd.status(),
                cmd.ptkpStatus(),
                cmd.hasNpwp(),
                cmd.npwp(),
                cmd.nik(),
                cmd.bankName(),
                cmd.bankAccountNo(),
                cmd.bankAccountHolder(),
                cmd.bpjsKesehatan(),
                cmd.bpjsJht(),
                cmd.bpjsJp(),
                cmd.jkkRiskClass(),
                LocalDateTime.now(clock)
        );
        Employee saved = employeeRepository.save(existing);
        markAllCalculatedRunsStale(actor);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.EMPLOYEE_UPDATED,
                "Employee", String.valueOf(saved.getId()),
                "Memperbarui data karyawan " + saved.getEmployeeNo());
        return saved;
    }

    public Employee deactivate(User actor, int employeeId, LocalDate endDate, int version) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        Employee existing = findEmployeeOrThrow(employeeId);
        if (existing.getVersion() != version) {
            throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
        }
        existing.deactivate(endDate, LocalDateTime.now(clock));
        Employee saved = employeeRepository.save(existing);
        markAllCalculatedRunsStale(actor);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.EMPLOYEE_DEACTIVATED,
                "Employee", String.valueOf(saved.getId()),
                "Menonaktifkan karyawan " + saved.getEmployeeNo() + " per " + endDate);
        return saved;
    }

    public SalaryRecord changeSalary(
            User actor,
            int employeeId,
            LocalDate effectiveFrom,
            long basicSalary,
            String reason
    ) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        Employee emp = findEmployeeOrThrow(employeeId);
        SalaryRecord record = new SalaryRecord(
                0, employeeId, effectiveFrom, basicSalary, reason, actor.getId(), LocalDateTime.now(clock)
        );
        YearMonth ym = YearMonth.from(effectiveFrom);
        Optional<PayrollRun> run = payrollRepository.findByPeriod(ym.getYear(), ym.getMonthValue());
        if (run.isPresent() && run.get().getStatus().isLocked()) {
            throw new InvalidStateException("Periode sudah dikunci dan tidak bisa diubah.");
        }
        SalaryRecord saved = employeeRepository.saveSalaryRecord(record);
        markCalculatedRunsFromStale(actor, ym);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.SALARY_CHANGED,
                "Employee", String.valueOf(employeeId),
                "Mengubah gaji pokok " + emp.getEmployeeNo() + " efektif " + effectiveFrom);
        return saved;
    }

    public void saveAllowances(User actor, int employeeId, List<EmployeeAllowance> allowances) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        Employee emp = findEmployeeOrThrow(employeeId);
        employeeRepository.replaceAllowances(employeeId, allowances);
        markAllCalculatedRunsStale(actor);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ALLOWANCES_UPDATED,
                "Employee", String.valueOf(employeeId),
                "Memperbarui tunjangan karyawan " + emp.getEmployeeNo() + " (" + allowances.size() + " item)");
    }

    public OpeningBalance saveOpeningBalance(
            User actor,
            int employeeId,
            int year,
            int monthsCovered,
            long grossIncome,
            long employeeJhtJp,
            long pph21Paid
    ) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        Employee emp = findEmployeeOrThrow(employeeId);
        int existingId = openingBalanceRepository.findByEmployeeAndYear(employeeId, year)
                .map(OpeningBalance::getId)
                .orElse(0);
        OpeningBalance saved = openingBalanceRepository.save(new OpeningBalance(
                existingId, employeeId, year, monthsCovered, grossIncome, employeeJhtJp, pph21Paid
        ));
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.OPENING_BALANCE_SAVED,
                "Employee", String.valueOf(employeeId),
                "Menyimpan saldo awal tahun " + year + " untuk " + emp.getEmployeeNo());
        return saved;
    }

    public List<Employee> search(User actor, EmployeeFilter filter, int offset, int limit) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        return employeeRepository.search(filter, offset, limit);
    }

    public long count(User actor, EmployeeFilter filter) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        return employeeRepository.count(filter);
    }

    public EmployeeDetail get(User actor, int employeeId) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        return new EmployeeDetail(findEmployeeOrThrow(employeeId), actor.getRole().can(Permission.REVEAL_SENSITIVE_FIELDS));
    }

    public Optional<Employee> getForSelf(User actor) {
        return employeeRepository.findByUserId(actor.getId());
    }

    public SensitiveFields revealSensitive(User actor, int employeeId) {
        UseCaseGuard.require(actor, Permission.REVEAL_SENSITIVE_FIELDS);
        Employee emp = findEmployeeOrThrow(employeeId);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.SENSITIVE_REVEALED,
                "Employee", String.valueOf(employeeId),
                "Menampilkan NIK/NPWP/rekening karyawan " + emp.getEmployeeNo());
        return new SensitiveFields(emp.getNik(), emp.getNpwp(), emp.getBankAccountNo());
    }

    public List<SalaryRecord> findSalaryHistory(User actor, int employeeId) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        return employeeRepository.findSalaryHistory(employeeId);
    }

    public List<EmployeeAllowance> findAllowances(User actor, int employeeId) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        return employeeRepository.findAllowances(employeeId);
    }

    public Optional<OpeningBalance> findOpeningBalance(User actor, int employeeId, int year) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        return openingBalanceRepository.findByEmployeeAndYear(employeeId, year);
    }

    public List<Employee> findExpiringContracts(User actor, int withinDays) {
        UseCaseGuard.require(actor, Permission.VIEW_EMPLOYEES);
        LocalDate today = LocalDate.now(clock);
        LocalDate limit = today.plusDays(withinDays);
        return employeeRepository.findBy(e -> e.getStatus() == EmployeeStatus.ACTIVE
                && e.getEndDate() != null
                && !e.getEndDate().isBefore(today)
                && !e.getEndDate().isAfter(limit));
    }

    private Employee findEmployeeOrThrow(int employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException("Karyawan tidak ditemukan."));
    }

    private Department requireDepartment(int departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new EntityNotFoundException("Departemen tidak ditemukan."));
    }

    private void markAllCalculatedRunsStale(User actor) {
        for (PayrollRun run : payrollRepository.findBy(r -> r.getStatus() == RunStatus.CALCULATED)) {
            run.markStale();
            payrollRepository.save(run);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_MARKED_STALE,
                    "PayrollRun", String.valueOf(run.getId()),
                    "Run periode " + run.getPeriodMonth() + "/" + run.getPeriodYear() + " ditandai usang karena perubahan data karyawan");
        }
    }

    private void markCalculatedRunsFromStale(User actor, YearMonth from) {
        for (PayrollRun run : payrollRepository.findBy(r -> r.getStatus() == RunStatus.CALCULATED
                && !YearMonth.of(r.getPeriodYear(), r.getPeriodMonth()).isBefore(from))) {
            run.markStale();
            payrollRepository.save(run);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_MARKED_STALE,
                    "PayrollRun", String.valueOf(run.getId()),
                    "Run periode " + run.getPeriodMonth() + "/" + run.getPeriodYear() + " ditandai usang karena perubahan gaji pokok");
        }
    }
}
