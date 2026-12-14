package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.ai.AiResponseCache;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskItem;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskReport;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.service.RiskScorer;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Penilaian risiko run payroll hibrid: skor deterministik oleh RiskScorer ditambah narasi tinjauan Finance via AI.
 */
public class RiskReviewUseCase {

    public record RiskReviewResult(RiskReport report, String aiNarrative, boolean numbersVerified) {
    }

    private final AiSupport aiSupport;
    private final IPayrollRepository payrollRepository;

    public RiskReviewUseCase(AiSupport aiSupport, IPayrollRepository payrollRepository) {
        this.aiSupport = aiSupport;
        this.payrollRepository = payrollRepository;
    }

    public RiskReport scoreOnly(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRun run = payrollRepository.findById(runId)
                .orElseThrow(() -> new EntityNotFoundException("Run payroll tidak ditemukan."));
        List<PayrollItem> items = payrollRepository.findItemsByRunId(runId);
        if (items.isEmpty()) {
            throw new ValidationException("Run belum memiliki hasil perhitungan untuk diperiksa risikonya.");
        }
        int currKey = run.getPeriodYear() * 12 + run.getPeriodMonth();
        PayrollRun previous = payrollRepository.findAll().stream()
                .filter(r -> r.getId() != runId && (r.getPeriodYear() * 12 + r.getPeriodMonth()) < currKey)
                .max(Comparator.comparingInt(r -> r.getPeriodYear() * 12 + r.getPeriodMonth()))
                .orElse(null);
        List<PayrollItem> prevItems = previous == null ? List.of() : payrollRepository.findItemsByRunId(previous.getId());

        Map<Integer, String> bankHashes = new HashMap<>();
        for (PayrollItem item : items) {
            if (item.getBankAccountNo() != null && !item.getBankAccountNo().isBlank()) {
                bankHashes.put(item.getEmployeeId(), AiResponseCache.cacheKey("bank", item.getBankAccountNo().trim()));
            }
        }
        return RiskScorer.score(runId, items, prevItems, bankHashes);
    }

    public RiskReviewResult analyzeWithNarrative(User actor, int runId) {
        RiskReport report = scoreOnly(actor, runId);
        StringBuilder sb = new StringBuilder();
        sb.append("Skor risiko total: ").append(report.totalScore()).append("/100\n");
        sb.append("Ringkasan: ").append(report.summaryNote()).append("\n");
        for (RiskItem item : report.items()) {
            sb.append("- ").append(item.employeeNo()).append(" [").append(item.severity()).append("] ")
                    .append(item.category()).append(": ").append(item.detail()).append("\n");
        }
        AiSupport.AiCallResult aiRes = aiSupport.callCached(
                actor,
                "risk",
                "Anda adalah peninjau risiko payroll Finance. Berikan poin pemeriksaan singkat dan pertanyaan klarifikasi sebelum persetujuan.",
                sb.toString(),
                false,
                "PayrollRun",
                String.valueOf(runId),
                "Analisis panel risiko skor " + report.totalScore()
        );
        return new RiskReviewResult(report, aiRes.content(), aiRes.numbersVerified());
    }
}
