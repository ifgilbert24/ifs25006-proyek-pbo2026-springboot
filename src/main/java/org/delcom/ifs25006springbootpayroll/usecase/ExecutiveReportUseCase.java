package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.model.DepartmentSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskReport;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import java.util.List;

/**
 * Penyusun laporan eksekutif bulanan satu halaman berbasis ringkasan periode, departemen, dan skor risiko.
 */
public class ExecutiveReportUseCase {

    public record ExecutiveReportResult(String narrative, RiskReport riskReport, boolean numbersVerified) {
    }

    private final AiSupport aiSupport;
    private final IPayrollRepository payrollRepository;
    private final ReportUseCase reportUseCase;
    private final RiskReviewUseCase riskReviewUseCase;
    private final PayrollPresenter presenter;

    public ExecutiveReportUseCase(
            AiSupport aiSupport,
            IPayrollRepository payrollRepository,
            ReportUseCase reportUseCase,
            RiskReviewUseCase riskReviewUseCase,
            PayrollPresenter presenter
    ) {
        this.aiSupport = aiSupport;
        this.payrollRepository = payrollRepository;
        this.reportUseCase = reportUseCase;
        this.riskReviewUseCase = riskReviewUseCase;
        this.presenter = presenter;
    }

    public ExecutiveReportResult generate(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRun run = payrollRepository.findById(runId)
                .orElseThrow(() -> new EntityNotFoundException("Run payroll tidak ditemukan."));
        RiskReport risk = riskReviewUseCase.scoreOnly(actor, runId);
        List<DepartmentSummary> depts = reportUseCase.departmentSummary(actor, runId);

        StringBuilder sb = new StringBuilder();
        sb.append("Periode: ").append(presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth())).append("\n")
                .append("Total Bruto: ").append(presenter.rupiah(run.getTotalGross())).append("\n")
                .append("Total Potongan: ").append(presenter.rupiah(run.getTotalDeductions())).append("\n")
                .append("Total PPh 21: ").append(presenter.rupiah(run.getTotalPph21())).append("\n")
                .append("Total Neto: ").append(presenter.rupiah(run.getTotalNet())).append("\n")
                .append("Total Biaya Perusahaan: ").append(presenter.rupiah(run.getTotalEmployerCost())).append("\n")
                .append("Skor Risiko: ").append(risk.totalScore()).append("/100 (").append(risk.summaryNote()).append(")\n")
                .append("Rincian per Departemen:\n");
        for (DepartmentSummary d : depts) {
            sb.append("- ").append(d.departmentName()).append(": ").append(d.employeeCount())
                    .append(" karyawan, Biaya ").append(presenter.rupiah(d.totalEmployerCost())).append("\n");
        }

        AiSupport.AiCallResult res = aiSupport.callCached(
                actor,
                "report",
                "Buat laporan eksekutif penggajian satu halaman memakai Markdown rapi (Ringkasan Biaya, Sorotan Risiko, dan Rekomendasi).",
                sb.toString(),
                false,
                "PayrollRun",
                String.valueOf(runId),
                "Laporan eksekutif bulanan"
        );
        return new ExecutiveReportResult(res.content(), risk, res.numbersVerified());
    }
}
