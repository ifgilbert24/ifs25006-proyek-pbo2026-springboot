package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Menghitung selisih komponen slip gaji vs bulan lalu secara deterministik dan menjelaskan penyebabnya via AI.
 */
public class PayslipDiffUseCase {

    public record LineDiff(LineCode code, String label, long previousAmount, long currentAmount, long delta) {
    }

    public record PayslipDiffResult(List<LineDiff> diffs, String aiExplanation, boolean numbersVerified) {
    }

    private final AiSupport aiSupport;
    private final PayslipUseCase payslipUseCase;
    private final PayrollPresenter presenter;

    public PayslipDiffUseCase(AiSupport aiSupport, PayslipUseCase payslipUseCase, PayrollPresenter presenter) {
        this.aiSupport = aiSupport;
        this.payslipUseCase = payslipUseCase;
        this.presenter = presenter;
    }

    public List<LineDiff> computeDiff(User actor, int itemId) {
        PayslipUseCase.PayslipEntry current = payslipUseCase.slip(actor, itemId);
        List<PayslipUseCase.PayslipEntry> history = payslipUseCase.mySlips(actor);
        PayrollItem prevItem = null;
        int currPeriod = current.run().getPeriodYear() * 12 + current.run().getPeriodMonth();
        for (PayslipUseCase.PayslipEntry entry : history) {
            int p = entry.run().getPeriodYear() * 12 + entry.run().getPeriodMonth();
            if (p < currPeriod) {
                prevItem = entry.item();
                break;
            }
        }
        Map<LineCode, Long> currMap = sumByCode(current.item());
        Map<LineCode, Long> prevMap = prevItem == null ? Map.of() : sumByCode(prevItem);
        List<LineDiff> diffs = new ArrayList<>();
        for (LineCode code : LineCode.values()) {
            long c = currMap.getOrDefault(code, 0L);
            long p = prevMap.getOrDefault(code, 0L);
            if (c != 0L || p != 0L) {
                diffs.add(new LineDiff(code, presenter.lineCodeLabel(code), p, c, c - p));
            }
        }
        return diffs;
    }

    public PayslipDiffResult explainChange(User actor, int itemId) {
        PayslipUseCase.PayslipEntry current = payslipUseCase.slip(actor, itemId);
        List<LineDiff> diffs = computeDiff(actor, itemId);
        StringBuilder sb = new StringBuilder();
        sb.append("Periode: ").append(presenter.periodLabel(current.run().getPeriodYear(), current.run().getPeriodMonth()))
                .append("\nGaji Bersih: ").append(presenter.rupiah(current.item().getNetPay())).append("\n");
        for (LineDiff d : diffs) {
            sb.append("- ").append(d.label()).append(": lalu ").append(presenter.rupiah(d.previousAmount()))
                    .append(" -> kini ").append(presenter.rupiah(d.currentAmount()))
                    .append(" (selisih ").append(presenter.rupiah(d.delta())).append(")\n");
        }
        AiSupport.AiCallResult res = aiSupport.callCached(
                actor,
                "payslip",
                "Jelaskan perubahan komponen slip gaji ini dengan bahasa ramah dan jelas tanpa mengarang angka baru.",
                sb.toString(),
                false,
                "PayrollItem",
                String.valueOf(itemId),
                "Penjelasan selisih slip gaji"
        );
        return new PayslipDiffResult(diffs, res.content(), res.numbersVerified());
    }

    private static Map<LineCode, Long> sumByCode(PayrollItem item) {
        Map<LineCode, Long> map = new EnumMap<>(LineCode.class);
        for (PayrollLine line : item.getLines()) {
            map.merge(line.code(), line.amount(), Long::sum);
        }
        return map;
    }
}
