package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.ScenarioResult;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;
import org.delcom.ifs25006springbootpayroll.domain.service.ScenarioSimulator;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Simulasi dan proyeksi biaya penggajian 3 sampai 12 bulan berbasis ScenarioSimulator tanpa menulis ke basis data.
 */
public class ForecastUseCase {

    public record ForecastResult(ScenarioResult scenario, String aiCommentary, boolean numbersVerified) {
    }

    private final AiSupport aiSupport;
    private final IRuleRepository ruleRepository;
    private final IPayrollRepository payrollRepository;
    private final PayrollPresenter presenter;
    private final Clock clock;

    public ForecastUseCase(
            AiSupport aiSupport,
            IRuleRepository ruleRepository,
            IPayrollRepository payrollRepository,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.aiSupport = aiSupport;
        this.ruleRepository = ruleRepository;
        this.payrollRepository = payrollRepository;
        this.presenter = presenter;
        this.clock = clock;
    }

    public ForecastResult simulateHire(
            User actor,
            String label,
            int count,
            long monthlyBasic,
            PtkpStatus ptkp,
            int months,
            boolean includeThr,
            boolean withAiNarrative
    ) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRules rules = ruleRepository.loadRules(LocalDate.now(clock));
        ScenarioResult sim = ScenarioSimulator.simulateHire(label, count, monthlyBasic, ptkp, rules, months, includeThr);
        return maybeNarrate(actor, sim, withAiNarrative);
    }

    public ForecastResult simulateRaise(
            User actor,
            String label,
            int runId,
            BigDecimal raisePercent,
            int months,
            boolean withAiNarrative
    ) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRules rules = ruleRepository.loadRules(LocalDate.now(clock));
        List<PayrollItem> baseline = payrollRepository.findItemsByRunId(runId);
        ScenarioResult sim = ScenarioSimulator.simulateSalaryRaise(label, baseline, raisePercent, rules, months);
        return maybeNarrate(actor, sim, withAiNarrative);
    }

    private ForecastResult maybeNarrate(User actor, ScenarioResult sim, boolean withAiNarrative) {
        if (!withAiNarrative) {
            return new ForecastResult(sim, "", true);
        }
        String ctx = "Skenario: " + sim.label()
                + "\nJumlah karyawan terdampak: " + sim.employeeCount()
                + "\nBruto per bulan: " + presenter.rupiah(sim.monthlyGross())
                + "\nPPh 21 per bulan: " + presenter.rupiah(sim.monthlyPph21())
                + "\nNeto per bulan: " + presenter.rupiah(sim.monthlyNet())
                + "\nTotal biaya perusahaan per bulan: " + presenter.rupiah(sim.monthlyEmployerCost())
                + "\nProyeksi total " + sim.months() + " bulan: " + presenter.rupiah(sim.projectedTotalCost());
        AiSupport.AiCallResult res = aiSupport.callCached(
                actor,
                "forecast",
                "Jelaskan ringkas dampak anggaran dan asumsi proyeksi biaya penggajian ini dalam Bahasa Indonesia untuk Finance/HR.",
                ctx,
                false,
                "Forecast",
                null,
                "Simulasi " + sim.label()
        );
        return new ForecastResult(sim, res.content(), res.numbersVerified());
    }
}
