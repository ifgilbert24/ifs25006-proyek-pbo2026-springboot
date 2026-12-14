package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;

import java.util.ArrayList;
import java.util.List;

/**
 * Penerjemah masalah kesiapan payroll menjadi daftar perbaikan terurut beserta tautan halaman tujuan.
 */
public class ReadinessAdvisorUseCase {

    public record ActionableIssue(ReadinessIssue issue, String targetRoute, String routeLabel) {
    }

    public record ReadinessAdvice(List<ActionableIssue> issues, String aiSummary) {
    }

    private final AiSupport aiSupport;
    private final PayrollUseCase payrollUseCase;

    public ReadinessAdvisorUseCase(AiSupport aiSupport, PayrollUseCase payrollUseCase) {
        this.aiSupport = aiSupport;
        this.payrollUseCase = payrollUseCase;
    }

    public List<ActionableIssue> mapIssues(User actor, int year, int month) {
        UseCaseGuard.require(actor, Permission.MANAGE_PAYROLL_RUN);
        List<ReadinessIssue> raw = payrollUseCase.readiness(actor, year, month);
        List<ActionableIssue> list = new ArrayList<>();
        for (ReadinessIssue issue : raw) {
            list.add(routeFor(issue));
        }
        return list;
    }

    public ReadinessAdvice advise(User actor, int year, int month) {
        List<ActionableIssue> mapped = mapIssues(actor, year, month);
        if (mapped.isEmpty()) {
            return new ReadinessAdvice(mapped, "Seluruh syarat kesiapan periode ini sudah terpenuhi. Run siap dihitung.");
        }
        StringBuilder sb = new StringBuilder("Daftar kendala kesiapan periode " + month + "/" + year + ":\n");
        for (ActionableIssue ai : mapped) {
            sb.append("- [").append(ai.issue().severity()).append("] ").append(ai.issue().message())
                    .append(" (halaman: ").append(ai.routeLabel()).append(")\n");
        }
        AiSupport.AiCallResult res = aiSupport.callCached(
                actor,
                "readiness",
                "Jelaskan urutan perbaikan masalah kesiapan payroll ini dalam Bahasa Indonesia praktis bagi HR.",
                sb.toString(),
                false,
                "PayrollRun",
                year + "-" + month,
                "Rekomendasi perbaikan kesiapan (" + mapped.size() + " item)"
        );
        return new ReadinessAdvice(mapped, res.content());
    }

    private static ActionableIssue routeFor(ReadinessIssue issue) {
        String route = issue.routeTarget();
        String label = "attendance".equals(route) ? "Buka Absensi" : "Buka Karyawan";
        return new ActionableIssue(issue, route, label);
    }
}
