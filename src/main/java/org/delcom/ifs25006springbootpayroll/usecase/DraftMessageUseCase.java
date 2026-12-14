package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

/**
 * Penyusun draf komunikasi internal HR/Finance yang selalu dapat disunting manusia sebelum dipakai.
 */
public class DraftMessageUseCase {

    public enum DraftKind {
        ANNOUNCEMENT,
        REMINDER,
        REJECT_REASON
    }

    private final AiSupport aiSupport;
    private final IPayrollRepository payrollRepository;
    private final PayrollPresenter presenter;

    public DraftMessageUseCase(AiSupport aiSupport, IPayrollRepository payrollRepository, PayrollPresenter presenter) {
        this.aiSupport = aiSupport;
        this.payrollRepository = payrollRepository;
        this.presenter = presenter;
    }

    public String generate(User actor, DraftKind kind, int runId) {
        if (kind == DraftKind.REJECT_REASON) {
            UseCaseGuard.require(actor, Permission.APPROVE_PAYROLL);
        } else {
            UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        }
        PayrollRun run = payrollRepository.findById(runId)
                .orElseThrow(() -> new EntityNotFoundException("Run payroll tidak ditemukan."));
        String period = presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth());
        String instruction = switch (kind) {
            case ANNOUNCEMENT -> "Susun draf pengumuman pencairan gaji yang hangat dan profesional.";
            case REMINDER -> "Susun pengingat singkat untuk melengkapi absensi dan tunjangan sebelum batas hitung.";
            case REJECT_REASON -> "Susun draf alasan penolakan run payroll yang sopan, konstruktif, dan spesifik.";
        };
        String ctx = "Periode: " + period + "\nStatus saat ini: " + presenter.statusLabel(run.getStatus())
                + "\nTotal Neto: " + presenter.rupiah(run.getTotalNet());
        return aiSupport.callCached(
                actor, "draft", instruction, ctx, false, "PayrollRun", String.valueOf(runId), "Draf " + kind.name()
        ).content();
    }
}
