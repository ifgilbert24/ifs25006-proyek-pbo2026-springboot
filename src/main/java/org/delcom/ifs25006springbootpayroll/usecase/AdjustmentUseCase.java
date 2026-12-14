package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;
import org.delcom.ifs25006springbootpayroll.domain.service.PayrollCalculator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Pengelolaan penyesuaian bulanan (bonus, THR, reimburse, potongan) dan usulan THR otomatis.
 */
public class AdjustmentUseCase {

    private final IAdjustmentRepository adjustmentRepository;
    private final IEmployeeRepository employeeRepository;
    private final IPayrollRepository payrollRepository;
    private final IRuleRepository ruleRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public AdjustmentUseCase(
            IAdjustmentRepository adjustmentRepository,
            IEmployeeRepository employeeRepository,
            IPayrollRepository payrollRepository,
            IRuleRepository ruleRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.adjustmentRepository = adjustmentRepository;
        this.employeeRepository = employeeRepository;
        this.payrollRepository = payrollRepository;
        this.ruleRepository = ruleRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<Adjustment> listByPeriod(User actor, int year, int month) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        return adjustmentRepository.findByPeriod(year, month);
    }

    public Adjustment add(
            User actor,
            int employeeId,
            int year,
            int month,
            AdjustmentKind kind,
            String name,
            long amount,
            boolean taxable,
            String note
    ) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Optional<PayrollRun> run = ensureUnlocked(year, month);
        employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException("Karyawan tidak ditemukan."));
        Adjustment saved = adjustmentRepository.save(new Adjustment(
                0, employeeId, year, month, kind, name, amount, taxable, note, actor.getId(), LocalDateTime.now(clock)
        ));
        markStaleIfCalculated(actor, run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ADJUSTMENT_CREATED,
                "Adjustment", String.valueOf(saved.getId()),
                "Menambah penyesuaian " + saved.getName() + " periode " + month + "/" + year);
        return saved;
    }

    public Adjustment update(
            User actor,
            int adjustmentId,
            AdjustmentKind kind,
            String name,
            long amount,
            boolean taxable,
            String note
    ) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Adjustment existing = adjustmentRepository.findById(adjustmentId)
                .orElseThrow(() -> new EntityNotFoundException("Penyesuaian tidak ditemukan."));
        Optional<PayrollRun> run = ensureUnlocked(existing.getPeriodYear(), existing.getPeriodMonth());
        existing.update(kind, name, amount, taxable, note);
        Adjustment saved = adjustmentRepository.save(existing);
        markStaleIfCalculated(actor, run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ADJUSTMENT_UPDATED,
                "Adjustment", String.valueOf(saved.getId()),
                "Mengubah penyesuaian " + saved.getName());
        return saved;
    }

    public void delete(User actor, int adjustmentId) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Adjustment existing = adjustmentRepository.findById(adjustmentId)
                .orElseThrow(() -> new EntityNotFoundException("Penyesuaian tidak ditemukan."));
        Optional<PayrollRun> run = ensureUnlocked(existing.getPeriodYear(), existing.getPeriodMonth());
        adjustmentRepository.deleteById(adjustmentId);
        markStaleIfCalculated(actor, run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ADJUSTMENT_DELETED,
                "Adjustment", String.valueOf(adjustmentId),
                "Menghapus penyesuaian " + existing.getName());
    }

    public long suggestThr(User actor, int employeeId, LocalDate referenceDate) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException("Karyawan tidak ditemukan."));
        long basicSalary = employeeRepository.findEffectiveSalary(employeeId, referenceDate)
                .map(SalaryRecord::getBasicSalary)
                .orElse(0L);
        long fixedAllowances = employeeRepository.findAllowances(employeeId).stream()
                .filter(a -> a.getKind() == AllowanceKind.FIXED_MONTHLY)
                .mapToLong(EmployeeAllowance::getAmount)
                .sum();
        PayrollRules rules = ruleRepository.loadRules(referenceDate);
        return PayrollCalculator.thr(emp, basicSalary + fixedAllowances, referenceDate, rules);
    }

    private Optional<PayrollRun> ensureUnlocked(int year, int month) {
        Optional<PayrollRun> run = payrollRepository.findByPeriod(year, month);
        if (run.isPresent() && run.get().getStatus().isLocked()) {
            throw new InvalidStateException("Periode sudah dikunci dan tidak bisa diubah.");
        }
        return run;
    }

    private void markStaleIfCalculated(User actor, Optional<PayrollRun> runOpt) {
        if (runOpt.isPresent() && runOpt.get().getStatus() == RunStatus.CALCULATED) {
            PayrollRun run = runOpt.get();
            run.markStale();
            payrollRepository.save(run);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_MARKED_STALE,
                    "PayrollRun", String.valueOf(run.getId()),
                    "Run periode " + run.getPeriodMonth() + "/" + run.getPeriodYear() + " ditandai usang karena perubahan penyesuaian");
        }
    }
}
