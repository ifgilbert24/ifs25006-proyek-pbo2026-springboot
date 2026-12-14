package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.BankMismatchWarning;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollInput;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollResult;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;
import org.delcom.ifs25006springbootpayroll.domain.service.PayrollCalculator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orkestrasi siklus run payroll: buat run, pemeriksaan kesiapan data, hitung atomik, persetujuan maker-checker, dan pembayaran.
 */
public class PayrollUseCase {

    private final IPayrollRepository payrollRepository;
    private final IEmployeeRepository employeeRepository;
    private final IDepartmentRepository departmentRepository;
    private final IAttendanceRepository attendanceRepository;
    private final IAdjustmentRepository adjustmentRepository;
    private final IOpeningBalanceRepository openingBalanceRepository;
    private final IRuleRepository ruleRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public PayrollUseCase(
            IPayrollRepository payrollRepository,
            IEmployeeRepository employeeRepository,
            IDepartmentRepository departmentRepository,
            IAttendanceRepository attendanceRepository,
            IAdjustmentRepository adjustmentRepository,
            IOpeningBalanceRepository openingBalanceRepository,
            IRuleRepository ruleRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.payrollRepository = payrollRepository;
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.attendanceRepository = attendanceRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.openingBalanceRepository = openingBalanceRepository;
        this.ruleRepository = ruleRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<PayrollRun> listRuns(User actor) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        return payrollRepository.findAll();
    }

    public PayrollRun getRun(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        return findRunOrThrow(runId);
    }

    public List<PayrollItem> listItems(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        return payrollRepository.findItemsByRunId(runId);
    }

    public PayrollRun createRun(User actor, int year, int month, int workingDays) {
        UseCaseGuard.require(actor, Permission.MANAGE_PAYROLL_RUN);
        YearMonth target = YearMonth.of(year, month);
        if (target.isAfter(YearMonth.now(clock))) {
            throw new ValidationException("Periode run tidak boleh melebihi bulan berjalan.");
        }
        if (payrollRepository.findByPeriod(year, month).isPresent()) {
            throw new ConflictException("Run untuk periode ini sudah ada.");
        }
        PayrollRun saved = payrollRepository.save(new PayrollRun(
                0, year, month,
                org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus.DRAFT,
                workingDays, actor.getId(),
                null, null, null, null, null, null, null, null,
                0, 0, 0, 0, 0, 0, LocalDateTime.now(clock)
        ));
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_CREATED,
                "PayrollRun", String.valueOf(saved.getId()),
                "Membuat run payroll periode " + month + "/" + year + " (" + workingDays + " hari kerja)");
        return saved;
    }

    public List<ReadinessIssue> readiness(User actor, int year, int month) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        Optional<PayrollRun> runOpt = payrollRepository.findByPeriod(year, month);
        int workingDays = runOpt.map(PayrollRun::getWorkingDays).orElseGet(() -> AttendanceUseCase.countWeekdays(year, month));
        YearMonth period = YearMonth.of(year, month);
        LocalDate periodStart = period.atDay(1);
        LocalDate periodEnd = period.atEndOfMonth();
        LocalDate today = LocalDate.now(clock);
        PayrollRules rules = ruleRepository.loadRules(periodEnd);

        Map<Integer, AttendanceRecord> attMap = attendanceRepository.findByPeriod(year, month).stream()
                .collect(Collectors.toMap(AttendanceRecord::getEmployeeId, Function.identity()));

        List<ReadinessIssue> issues = new ArrayList<>();
        for (Employee emp : employeeRepository.findAll()) {
            if (emp.getStatus() == EmployeeStatus.ACTIVE && emp.getEndDate() != null && emp.getEndDate().isBefore(periodStart)) {
                issues.add(new ReadinessIssue(
                        Severity.ERROR, emp.getId(), emp.getEmployeeNo() + " - " + emp.getFullName(),
                        "Kontrak sudah berakhir sebelum awal periode tetapi status masih aktif.",
                        "employees/" + emp.getId()
                ));
                continue;
            }
            if (!isEligibleInPeriod(emp, period)) {
                continue;
            }
            String label = emp.getEmployeeNo() + " - " + emp.getFullName();
            Optional<SalaryRecord> sal = employeeRepository.findEffectiveSalary(emp.getId(), periodEnd);
            if (sal.isEmpty()) {
                issues.add(new ReadinessIssue(
                        Severity.ERROR, emp.getId(), label,
                        "Belum memiliki gaji pokok yang berlaku pada periode ini.",
                        "employees/" + emp.getId()
                ));
            } else if (sal.get().getBasicSalary() < rules.minimumWage()) {
                issues.add(new ReadinessIssue(
                        Severity.WARNING, emp.getId(), label,
                        "Gaji pokok berada di bawah upah minimum yang dikonfigurasi.",
                        "employees/" + emp.getId()
                ));
            }

            AttendanceRecord att = attMap.get(emp.getId());
            if (att == null) {
                issues.add(new ReadinessIssue(
                        Severity.ERROR, emp.getId(), label,
                        "Absensi periode ini belum diisi.",
                        "attendance"
                ));
            } else {
                if (att.totalDays() > workingDays) {
                    issues.add(new ReadinessIssue(
                            Severity.ERROR, emp.getId(), label,
                            "Total hari absensi melebihi jumlah hari kerja run (" + workingDays + ").",
                            "attendance"
                    ));
                }
                if (att.getOvertimeWeekdayHours().compareTo(rules.overtimeWeekdayWarnLimit()) > 0) {
                    issues.add(new ReadinessIssue(
                            Severity.WARNING, emp.getId(), label,
                            "Jam lembur hari kerja melebihi batas bulanan PP 35/2021.",
                            "attendance"
                    ));
                }
            }

            if (!emp.getBankAccountHolder().trim().equalsIgnoreCase(emp.getFullName().trim())) {
                issues.add(new ReadinessIssue(
                        Severity.WARNING, emp.getId(), label,
                        "Nama pemilik rekening berbeda dari nama karyawan.",
                        "employees/" + emp.getId()
                ));
            }
            if (emp.getEndDate() != null && !emp.getEndDate().isBefore(today) && !emp.getEndDate().isAfter(today.plusDays(30))) {
                issues.add(new ReadinessIssue(
                        Severity.WARNING, emp.getId(), label,
                        "Kontrak karyawan akan berakhir dalam 30 hari.",
                        "employees/" + emp.getId()
                ));
            }
        }
        return issues;
    }

    public PayrollRun calculate(User actor, int runId, BiConsumer<Integer, Integer> progress) {
        UseCaseGuard.require(actor, Permission.MANAGE_PAYROLL_RUN);
        PayrollRun run = findRunOrThrow(runId);
        if (run.getStatus().isLocked()) {
            throw new InvalidStateException("Periode sudah dikunci dan tidak bisa diubah.");
        }
        List<ReadinessIssue> issues = readiness(actor, run.getPeriodYear(), run.getPeriodMonth());
        long errors = issues.stream().filter(i -> i.severity() == Severity.ERROR).count();
        if (errors > 0) {
            throw new ValidationException("Ada " + errors + " masalah data yang harus diperbaiki sebelum menghitung.");
        }

        YearMonth period = YearMonth.of(run.getPeriodYear(), run.getPeriodMonth());
        LocalDate periodEnd = period.atEndOfMonth();
        PayrollRules rules = ruleRepository.loadRules(periodEnd);

        Map<Integer, String> deptNames = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        Map<Integer, AttendanceRecord> attMap = attendanceRepository.findByPeriod(run.getPeriodYear(), run.getPeriodMonth()).stream()
                .collect(Collectors.toMap(AttendanceRecord::getEmployeeId, Function.identity()));
        Map<Integer, List<Adjustment>> adjMap = adjustmentRepository.findByPeriod(run.getPeriodYear(), run.getPeriodMonth()).stream()
                .collect(Collectors.groupingBy(Adjustment::getEmployeeId));

        List<Employee> employees = employeeRepository.findAll().stream()
                .filter(e -> isEligibleInPeriod(e, period))
                .toList();

        List<PayrollItem> calculatedItems = new ArrayList<>(employees.size());
        long totalGross = 0L;
        long totalDeductions = 0L;
        long totalNet = 0L;
        long totalPph21 = 0L;
        long totalEmployerCost = 0L;

        int totalCount = employees.size();
        for (int idx = 0; idx < totalCount; idx++) {
            Employee emp = employees.get(idx);
            long basicSalary = employeeRepository.findEffectiveSalary(emp.getId(), periodEnd)
                    .orElseThrow().getBasicSalary();
            YtdFigures systemYtd = payrollRepository.findYtd(emp.getId(), period.getYear(), period.getMonthValue());
            OpeningBalance opening = openingBalanceRepository.findByEmployeeAndYear(emp.getId(), period.getYear()).orElse(null);
            long prevGross = systemYtd.prevTaxableGross() + (opening == null ? 0L : opening.getGrossIncome());
            long prevJhtJp = systemYtd.prevEmployeeJhtJp() + (opening == null ? 0L : opening.getEmployeeJhtJp());
            long prevPph = systemYtd.prevPph21Paid() + (opening == null ? 0L : opening.getPph21Paid());
            int monthsWorked = countMonthsWorkedInYear(emp, period);
            boolean isLastTaxPeriod = period.getMonthValue() == 12
                    || (emp.getEndDate() != null && YearMonth.from(emp.getEndDate()).equals(period));

            PayrollInput input = new PayrollInput(
                    emp,
                    deptNames.get(emp.getDepartmentId()),
                    basicSalary,
                    employeeRepository.findAllowances(emp.getId()),
                    attMap.get(emp.getId()),
                    adjMap.getOrDefault(emp.getId(), List.of()),
                    period,
                    run.getWorkingDays(),
                    new YtdFigures(monthsWorked, prevGross, prevJhtJp, prevPph),
                    isLastTaxPeriod
            );
            PayrollResult result = PayrollCalculator.calculate(input, rules);
            PayrollItem item = result.item();
            calculatedItems.add(item);

            totalGross += item.getGrossIncome();
            totalDeductions += item.getTotalDeductions();
            totalNet += item.getNetPay();
            totalPph21 += item.getPph21();
            totalEmployerCost += item.getEmployerCost();

            if (progress != null) {
                progress.accept(idx + 1, totalCount);
            }
        }

        run.markCalculated(
                actor.getId(), LocalDateTime.now(clock), rules.effectiveDate(),
                totalGross, totalDeductions, totalNet, totalPph21, totalEmployerCost
        );
        PayrollRun saved = payrollRepository.saveCalculatedRun(run, calculatedItems);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_CALCULATED,
                "PayrollRun", String.valueOf(saved.getId()),
                "Menghitung payroll " + period.getMonthValue() + "/" + period.getYear() + " (" + totalCount + " karyawan)");
        return saved;
    }

    public List<ReadinessIssue> approvalChecks(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRun run = findRunOrThrow(runId);
        List<ReadinessIssue> issues = new ArrayList<>();
        if (run.isStale()) {
            issues.add(new ReadinessIssue(
                    Severity.ERROR, null, "Run Payroll",
                    "Data periode ini berubah sejak dihitung. Hitung ulang sebelum menyetujui.",
                    "payroll/" + runId
            ));
        }
        List<PayrollItem> items = payrollRepository.findItemsByRunId(runId);
        for (PayrollItem item : items) {
            if (item.getNetPay() < 0L) {
                issues.add(new ReadinessIssue(
                        Severity.ERROR, item.getEmployeeId(), item.getEmployeeNo() + " - " + item.getEmployeeName(),
                        "Gaji bersih (net pay) bernilai negatif.",
                        "payroll/" + runId
                ));
            }
        }
        YearMonth period = YearMonth.of(run.getPeriodYear(), run.getPeriodMonth());
        long activeCount = employeeRepository.findAll().stream()
                .filter(e -> isEligibleInPeriod(e, period))
                .count();
        if (items.size() != activeCount) {
            issues.add(new ReadinessIssue(
                    Severity.ERROR, null, "Run Payroll",
                    "Jumlah item slip (" + items.size() + ") tidak sama dengan jumlah karyawan aktif periode (" + activeCount + ").",
                    "payroll/" + runId
            ));
        }
        return issues;
    }

    public PayrollRun approve(User actor, int runId, int expectedVersion) {
        UseCaseGuard.require(actor, Permission.APPROVE_PAYROLL);
        PayrollRun run = findRunOrThrow(runId);
        if (run.getVersion() != expectedVersion) {
            throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
        }
        List<ReadinessIssue> checks = approvalChecks(actor, runId);
        if (!checks.isEmpty()) {
            throw new ValidationException(checks.getFirst().message());
        }
        run.approve(actor.getId(), LocalDateTime.now(clock));
        PayrollRun saved = payrollRepository.save(run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_APPROVED,
                "PayrollRun", String.valueOf(saved.getId()),
                "Menyetujui payroll periode " + saved.getPeriodMonth() + "/" + saved.getPeriodYear());
        return saved;
    }

    public PayrollRun reject(User actor, int runId, int expectedVersion, String reason) {
        UseCaseGuard.require(actor, Permission.APPROVE_PAYROLL);
        PayrollRun run = findRunOrThrow(runId);
        if (run.getVersion() != expectedVersion) {
            throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
        }
        run.reject(reason);
        PayrollRun saved = payrollRepository.save(run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_REJECTED,
                "PayrollRun", String.valueOf(saved.getId()),
                "Menolak payroll periode " + saved.getPeriodMonth() + "/" + saved.getPeriodYear() + ": " + saved.getRejectReason());
        return saved;
    }

    public List<BankMismatchWarning> previewBankMismatches(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.PAY_AND_EXPORT_BANK);
        Map<Integer, Employee> empMap = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        List<BankMismatchWarning> warnings = new ArrayList<>();
        for (PayrollItem item : payrollRepository.findItemsByRunId(runId)) {
            Employee current = empMap.get(item.getEmployeeId());
            if (current != null && (!current.getBankName().equals(item.getBankName())
                    || !current.getBankAccountNo().equals(item.getBankAccountNo())
                    || !current.getBankAccountHolder().equals(item.getBankAccountHolder()))) {
                warnings.add(new BankMismatchWarning(
                        item.getEmployeeNo(),
                        item.getEmployeeName(),
                        item.getBankName() + " - " + item.getBankAccountHolder(),
                        current.getBankName() + " - " + current.getBankAccountHolder()
                ));
            }
        }
        return warnings;
    }

    public PayrollRun markPaid(User actor, int runId, int expectedVersion, LocalDate paidDate) {
        UseCaseGuard.require(actor, Permission.PAY_AND_EXPORT_BANK);
        if (paidDate == null || paidDate.isAfter(LocalDate.now(clock))) {
            throw new ValidationException("Tanggal bayar wajib diisi dan tidak boleh melebihi hari ini.");
        }
        PayrollRun run = findRunOrThrow(runId);
        if (run.getVersion() != expectedVersion) {
            throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
        }
        run.markPaid(actor.getId(), paidDate.atTime(LocalTime.now(clock)));
        PayrollRun saved = payrollRepository.save(run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_PAID,
                "PayrollRun", String.valueOf(saved.getId()),
                "Menandai payroll periode " + saved.getPeriodMonth() + "/" + saved.getPeriodYear() + " dibayar pada " + paidDate);
        return saved;
    }

    public void deleteRun(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.MANAGE_PAYROLL_RUN);
        PayrollRun run = findRunOrThrow(runId);
        if (run.getStatus().isLocked()) {
            throw new InvalidStateException("Periode sudah dikunci dan tidak bisa diubah.");
        }
        payrollRepository.deleteById(runId);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_DELETED,
                "PayrollRun", String.valueOf(runId),
                "Menghapus run payroll periode " + run.getPeriodMonth() + "/" + run.getPeriodYear());
    }

    private PayrollRun findRunOrThrow(int runId) {
        return payrollRepository.findById(runId)
                .orElseThrow(() -> new EntityNotFoundException("Run payroll tidak ditemukan."));
    }

    private static boolean isEligibleInPeriod(Employee emp, YearMonth period) {
        if (emp.getJoinDate().isAfter(period.atEndOfMonth())) {
            return false;
        }
        if (emp.getEndDate() != null) {
            return !emp.getEndDate().isBefore(period.atDay(1));
        }
        return true;
    }

    private static int countMonthsWorkedInYear(Employee emp, YearMonth period) {
        int months = 0;
        for (int m = 1; m <= period.getMonthValue(); m++) {
            YearMonth ym = YearMonth.of(period.getYear(), m);
            if (!emp.getJoinDate().isAfter(ym.atEndOfMonth())) {
                months++;
            }
        }
        return months;
    }
}
