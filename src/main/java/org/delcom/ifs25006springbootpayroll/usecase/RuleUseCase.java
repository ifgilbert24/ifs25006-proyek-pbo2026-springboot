package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Pengelolaan aturan regulasi penggajian berversi dan peninjauan tabel TER.
 */
public class RuleUseCase {

    private final IRuleRepository ruleRepository;
    private final IPayrollRepository payrollRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public RuleUseCase(
            IRuleRepository ruleRepository,
            IPayrollRepository payrollRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.ruleRepository = ruleRepository;
        this.payrollRepository = payrollRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public PayrollRules current(User actor, LocalDate asOf) {
        UseCaseGuard.require(actor, Permission.VIEW_RULES);
        return ruleRepository.loadRules(asOf);
    }

    public List<RuleEntry> listRules(User actor) {
        UseCaseGuard.require(actor, Permission.VIEW_RULES);
        return ruleRepository.findAllRules();
    }

    public List<TerRate> listTerRates(User actor, String category, LocalDate asOf) {
        UseCaseGuard.require(actor, Permission.VIEW_RULES);
        return ruleRepository.findTerRates(category, asOf);
    }

    public void addVersion(User actor, String code, String value, LocalDate effectiveFrom, String sourceNote) {
        UseCaseGuard.require(actor, Permission.EDIT_RULES);
        if (code == null || code.isBlank() || value == null || value.isBlank() || effectiveFrom == null) {
            throw new ValidationException("Kode aturan, nilai, dan tanggal berlaku wajib diisi.");
        }
        payrollRepository.findLastApprovedOrPaidRun().ifPresent(last -> {
            LocalDate lockedEnd = YearMonth.of(last.getPeriodYear(), last.getPeriodMonth()).atEndOfMonth();
            if (!effectiveFrom.isAfter(lockedEnd)) {
                throw new ValidationException("Tanggal berlaku aturan baru harus setelah akhir periode run terakhir yang disetujui.");
            }
        });
        RuleEntry entry = new RuleEntry(code.trim(), value.trim(), effectiveFrom, sourceNote == null ? null : sourceNote.trim());
        ruleRepository.saveRuleVersion(entry);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RULES_UPDATED, "PayrollRule", entry.code(),
                "Menambah versi aturan " + entry.code() + " efektif " + entry.effectiveFrom());
    }
}
