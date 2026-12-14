package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.model.BankTransferRow;
import org.delcom.ifs25006springbootpayroll.domain.model.BpjsRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.model.DepartmentSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.PeriodSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.PphRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Laporan rekapitulasi penggajian, departemen, BPJS, PPh 21, dan baris transfer bank.
 */
public class ReportUseCase {

    private final IPayrollRepository payrollRepository;
    private final IAuditRepository auditRepository;
    private final PayrollPresenter presenter;
    private final Clock clock;

    public ReportUseCase(
            IPayrollRepository payrollRepository,
            IAuditRepository auditRepository,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.payrollRepository = payrollRepository;
        this.auditRepository = auditRepository;
        this.presenter = presenter;
        this.clock = clock;
    }

    public PeriodSummary periodSummary(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRun run = findRunOrThrow(runId);
        int count = payrollRepository.findItemsByRunId(runId).size();
        return new PeriodSummary(
                run.getPeriodYear(),
                run.getPeriodMonth(),
                run.getStatus(),
                count,
                run.getTotalGross(),
                run.getTotalDeductions(),
                run.getTotalPph21(),
                run.getTotalNet(),
                run.getTotalEmployerCost()
        );
    }

    public List<DepartmentSummary> departmentSummary(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        findRunOrThrow(runId);
        Map<String, List<PayrollItem>> byDept = new LinkedHashMap<>();
        for (PayrollItem item : payrollRepository.findItemsByRunId(runId)) {
            byDept.computeIfAbsent(item.getDepartmentName(), k -> new ArrayList<>()).add(item);
        }
        List<DepartmentSummary> summaries = new ArrayList<>();
        for (Map.Entry<String, List<PayrollItem>> entry : byDept.entrySet()) {
            long gross = 0L;
            long ded = 0L;
            long pph = 0L;
            long net = 0L;
            long er = 0L;
            for (PayrollItem i : entry.getValue()) {
                gross += i.getGrossIncome();
                ded += i.getTotalDeductions();
                pph += i.getPph21();
                net += i.getNetPay();
                er += i.getEmployerCost();
            }
            summaries.add(new DepartmentSummary(entry.getKey(), entry.getValue().size(), gross, ded, pph, net, er));
        }
        return summaries;
    }

    public List<BpjsRecapRow> bpjsRecap(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        findRunOrThrow(runId);
        List<BpjsRecapRow> rows = new ArrayList<>();
        for (PayrollItem item : payrollRepository.findItemsByRunId(runId)) {
            long kesEmp = 0, kesEr = 0, jhtEmp = 0, jhtEr = 0, jpEmp = 0, jpEr = 0, jkkEr = 0, jkmEr = 0;
            for (PayrollLine line : item.getLines()) {
                switch (line.code()) {
                    case BPJS_KES_EMP -> kesEmp = line.amount();
                    case BPJS_KES_ER -> kesEr = line.amount();
                    case BPJS_JHT_EMP -> jhtEmp = line.amount();
                    case BPJS_JHT_ER -> jhtEr = line.amount();
                    case BPJS_JP_EMP -> jpEmp = line.amount();
                    case BPJS_JP_ER -> jpEr = line.amount();
                    case BPJS_JKK_ER -> jkkEr = line.amount();
                    case BPJS_JKM_ER -> jkmEr = line.amount();
                    default -> {
                    }
                }
            }
            rows.add(new BpjsRecapRow(
                    item.getEmployeeNo(), item.getEmployeeName(),
                    kesEmp, kesEr, jhtEmp, jhtEr, jpEmp, jpEr, jkkEr, jkmEr
            ));
        }
        return rows;
    }

    public List<PphRecapRow> pphRecap(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        findRunOrThrow(runId);
        return payrollRepository.findItemsByRunId(runId).stream()
                .map(i -> new PphRecapRow(
                        i.getEmployeeNo(),
                        i.getEmployeeName(),
                        i.getPtkpStatus().label(),
                        i.isHasNpwp(),
                        i.getTaxMethod(),
                        i.getGrossIncome(),
                        i.getPph21()
                ))
                .toList();
    }

    public List<BankTransferRow> bankTransferRows(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.PAY_AND_EXPORT_BANK);
        PayrollRun run = findRunOrThrow(runId);
        if (!run.getStatus().isLocked()) {
            throw new InvalidStateException("Berkas transfer bank hanya tersedia untuk run yang sudah disetujui atau dibayar.");
        }
        String ref = "Gaji " + presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth());
        List<BankTransferRow> rows = payrollRepository.findItemsByRunId(runId).stream()
                .map(i -> new BankTransferRow(
                        i.getEmployeeNo(),
                        i.getBankAccountHolder(),
                        i.getBankName(),
                        i.getBankAccountNo(),
                        i.getNetPay(),
                        ref
                ))
                .toList();
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.BANK_EXPORTED,
                "PayrollRun", String.valueOf(runId),
                "Mengunduh berkas transfer bank periode " + run.getPeriodMonth() + "/" + run.getPeriodYear() + " (" + rows.size() + " baris)");
        return rows;
    }

    private PayrollRun findRunOrThrow(int runId) {
        return payrollRepository.findById(runId)
                .orElseThrow(() -> new EntityNotFoundException("Run payroll tidak ditemukan."));
    }
}
