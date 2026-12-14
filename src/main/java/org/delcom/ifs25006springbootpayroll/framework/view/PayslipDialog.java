package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.framework.view.component.AiInsightCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MarkdownView;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipDiffUseCase;

import java.util.List;

/**
 * Dialog pratinjau dan cetak slip gaji yang menampilkan komponen, penjelasan AI, dan perbandingan selisih bulan lalu.
 */
public class PayslipDialog extends Dialog {

    public PayslipDialog(
            String companyName,
            PayrollRun run,
            PayrollItem item,
            PayrollPresenter presenter
    ) {
        this(companyName, run, item, presenter, null, null, null);
    }

    public PayslipDialog(
            String companyName,
            PayrollRun run,
            PayrollItem item,
            PayrollPresenter presenter,
            AiAssistantUseCase aiAssistantUseCase,
            User actor
    ) {
        this(companyName, run, item, presenter, aiAssistantUseCase, null, actor);
    }

    public PayslipDialog(
            String companyName,
            PayrollRun run,
            PayrollItem item,
            PayrollPresenter presenter,
            AiAssistantUseCase aiAssistantUseCase,
            PayslipDiffUseCase payslipDiffUseCase,
            User actor
    ) {
        setHeaderTitle("Slip Gaji " + presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth()));
        setWidth("min(760px, 95vw)");
        setCloseOnEsc(true);

        Div sheet = new Div();
        sheet.addClassName("pr-payslip-sheet");

        Div kop = new Div();
        kop.addClassName("pr-payslip-kop-grad");
        kop.getStyle()
                .set("display", "flex")
                .set("justify-content", "space-between")
                .set("align-items", "flex-start")
                .set("flex-wrap", "wrap")
                .set("gap", "0.5rem")
                .set("margin-bottom", "0.75rem")
                .set("border-bottom", "2px solid var(--pr-border)");
        H2 company = new H2(companyName);
        Span periodTag = new Span("SLIP GAJI RESMI | " + presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth()));
        periodTag.addClassName("pr-badge");
        periodTag.addClassName("pr-badge-approved");
        kop.add(company, periodTag);

        Paragraph empInfo = new Paragraph(
                item.getEmployeeNo() + " | " + item.getEmployeeName()
                        + " | " + item.getDepartmentName() + " - " + item.getPositionTitle()
                        + " | PTKP " + item.getPtkpStatus().label()
        );
        empInfo.addClassName("pr-small");
        sheet.add(kop, empInfo);

        List<PayrollLine> earnings = item.getLines().stream().filter(l -> l.kind() == LineKind.EARNING).toList();
        List<PayrollLine> deductions = item.getLines().stream().filter(l -> l.kind() == LineKind.DEDUCTION).toList();
        List<PayrollLine> taxes = item.getLines().stream().filter(l -> l.kind() == LineKind.TAX).toList();
        List<PayrollLine> employer = item.getLines().stream().filter(l -> l.kind() == LineKind.EMPLOYER_CONTRIBUTION).toList();

        sheet.add(sectionTitle("Pendapatan"), buildLinesTable(earnings, presenter, "Total Pendapatan Bruto", item.getGrossIncome(), false));
        sheet.add(sectionTitle("Potongan & Iuran Karyawan"), buildLinesTable(deductions, presenter, "Total Potongan", item.getTotalDeductions(), false));

        if (!taxes.isEmpty()) {
            String taxSuffix = " (" + presenter.taxMethodLabel(item.getTaxMethod())
                    + (item.getPph21() < 0 ? ", pengembalian" : "") + ")";
            sheet.add(sectionTitle("Pajak Penghasilan"), buildLinesTable(taxes, presenter, "PPh 21" + taxSuffix, item.getPph21(), true));
        }

        Div netBox = new Div(
                new Span("Gaji Bersih (Take-Home Pay)"),
                new Span(presenter.rupiah(item.getNetPay()))
        );
        netBox.addClassName("pr-payslip-net");
        netBox.addClassName("pr-money");
        sheet.add(netBox);

        Paragraph bankInfo = new Paragraph(
                "Rekening Penerima: " + item.getBankName() + " "
                        + presenter.maskAccount(item.getBankAccountNo())
                        + " a.n. " + item.getBankAccountHolder()
        );
        bankInfo.addClassName("pr-small");
        sheet.add(bankInfo);

        if (!employer.isEmpty()) {
            long totalEr = employer.stream().mapToLong(PayrollLine::amount).sum();
            sheet.add(sectionTitle("Informasi Kontribusi Perusahaan (Tidak Dipotong dari Gaji)"),
                    buildLinesTable(employer, presenter, "Total Kontribusi Perusahaan", totalEr, false));
        }

        Paragraph signatureNote = new Paragraph("Dokumen ini diterbitkan secara elektronik oleh Sistem Penggajian "
                + companyName + " dan sah tanpa tanda tangan basah.");
        signatureNote.addClassName("pr-small");
        signatureNote.getStyle()
                .set("margin-top", "1rem")
                .set("padding-top", "0.75rem")
                .set("border-top", "1px dashed var(--pr-border)");
        sheet.add(signatureNote);

        AiInsightCard aiCard = new AiInsightCard("Penjelasan Slip Gaji");
        aiCard.getStyle().set("margin-top", "0.75rem");

        Div diffWrap = new Div();
        diffWrap.setVisible(false);

        add(sheet, diffWrap, aiCard);

        if (aiAssistantUseCase != null && actor != null) {
            Button explainBtn = new Button("Jelaskan Slip Ini (AI)", e -> {
                try {
                    String explanation = aiAssistantUseCase.explainPayslip(actor, item.getId());
                    aiCard.showResult("Penjelasan Slip Gaji", explanation);
                } catch (DomainException ex) {
                    aiCard.showDisabledOrError(ex.getMessage());
                }
            });
            explainBtn.setId("payslip-ai-explain");
            explainBtn.addClassName("pr-no-print");
            explainBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
            getFooter().add(explainBtn);
        }

        if (payslipDiffUseCase != null && actor != null) {
            Button diffBtn = new Button("Kenapa Gaji Berubah?", e -> {
                diffWrap.removeAll();
                try {
                    PayslipDiffUseCase.PayslipDiffResult res = payslipDiffUseCase.explainChange(actor, item.getId());
                    Grid<PayslipDiffUseCase.LineDiff> diffGrid = new Grid<>(PayslipDiffUseCase.LineDiff.class, false);
                    diffGrid.addColumn(PayslipDiffUseCase.LineDiff::label).setHeader("Komponen").setAutoWidth(true);
                    diffGrid.addColumn(d -> presenter.rupiah(d.previousAmount())).setHeader("Lalu").setAutoWidth(true);
                    diffGrid.addColumn(d -> presenter.rupiah(d.currentAmount())).setHeader("Kini").setAutoWidth(true);
                    diffGrid.addColumn(d -> presenter.rupiah(d.delta())).setHeader("Selisih").setAutoWidth(true);
                    diffGrid.setItems(res.diffs());
                    diffGrid.setAllRowsVisible(true);
                    diffWrap.add(
                            res.numbersVerified() ? StatusBadge.info("Angka terverifikasi") : StatusBadge.danger("Perlu dicek"),
                            diffGrid,
                            new MarkdownView(res.aiExplanation())
                    );
                    diffWrap.setVisible(true);
                } catch (DomainException ex) {
                    aiCard.showDisabledOrError(ex.getMessage());
                }
            });
            diffBtn.setId("payslip-ai-diff");
            diffBtn.addClassName("pr-no-print");
            getFooter().add(diffBtn);
        }

        Button printBtn = new Button("Cetak Slip", e ->
                getUI().ifPresent(ui -> ui.getPage().executeJs("window.print()")));
        printBtn.setId("payslip-print");
        printBtn.addClassName("pr-no-print");
        printBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        Button closeBtn = new Button("Tutup", e -> close());
        closeBtn.addClassName("pr-no-print");
        getFooter().add(closeBtn, printBtn);
    }

    private static H3 sectionTitle(String text) {
        H3 h3 = new H3(text);
        h3.getStyle().set("margin", "0.85rem 0 0.35rem 0").set("font-size", "1rem");
        return h3;
    }

    private static Div buildLinesTable(
            List<PayrollLine> lines,
            PayrollPresenter presenter,
            String totalLabel,
            long totalAmount,
            boolean highlightNegativeAsRefund
    ) {
        StringBuilder rows = new StringBuilder();
        for (PayrollLine l : lines) {
            String formatted = presenter.rupiah(l.amount());
            String valClass = (highlightNegativeAsRefund && l.amount() < 0) ? "pr-num-col pr-money-neg" : "pr-num-col pr-money";
            rows.append("<tr><td>").append(escapeHtml(l.label())).append("</td>")
                    .append("<td class='").append(valClass).append("'>").append(escapeHtml(formatted)).append("</td></tr>");
        }
        String totalFmt = presenter.rupiah(totalAmount);
        rows.append("<tr style='font-weight:700;'><td>").append(escapeHtml(totalLabel)).append("</td>")
                .append("<td class='pr-num-col pr-money'>").append(escapeHtml(totalFmt)).append("</td></tr>");

        Div wrap = new Div();
        wrap.addClassName("pr-table-scroll");
        wrap.getElement().setProperty("innerHTML",
                "<table class='pr-table'><thead><tr><th>Komponen</th><th class='pr-num-col'>Nominal</th></tr></thead>"
                        + "<tbody>" + rows + "</tbody></table>");
        return wrap;
    }

    private static String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
