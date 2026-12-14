package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.shared.communication.PushMode;
import org.delcom.ifs25006springbootpayroll.adapter.export.CsvExporter;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.BankMismatchWarning;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskItem;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskReport;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.AiInsightCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ConfirmActionDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.component.KpiCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MarkdownView;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ReadinessPanel;
import org.delcom.ifs25006springbootpayroll.framework.view.component.RunStepper;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.framework.view.component.WaterfallChart;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DraftMessageUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ExecutiveReportUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipDiffUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ReadinessAdvisorUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ReportUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.RiskReviewUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Halaman detail run payroll dengan kesiapan, skor risiko, laporan eksekutif AI, perbandingan periode, dan maker-checker.
 */
@Route(value = "payroll/:id", layout = MainLayout.class)
@PageTitle("Detail Run Payroll - Sistem Penggajian")
public class PayrollRunDetailView extends VerticalLayout implements BeforeEnterObserver {

    private record ItemComparison(String employeeNo, String employeeName, long prevNet, long currNet, long delta, boolean flagged) {
    }

    private final PayrollUseCase payrollUseCase;
    private final ReportUseCase reportUseCase;
    private final AiAssistantUseCase aiAssistantUseCase;
    private final RiskReviewUseCase riskReviewUseCase;
    private final ReadinessAdvisorUseCase readinessAdvisorUseCase;
    private final DraftMessageUseCase draftMessageUseCase;
    private final ExecutiveReportUseCase executiveReportUseCase;
    private final PayslipDiffUseCase payslipDiffUseCase;
    private final CsvExporter csvExporter;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final AppConfig.AppSettings appSettings;
    private final PayrollPresenter presenter;
    private final Clock clock;

    private final Div headerWrap = new Div();
    private final Div stepperWrap = new Div();
    private final Div staleBanner = new Div();
    private final Div progressCard = new Div();
    private final ProgressBar progressBar = new ProgressBar();
    private final Paragraph progressLabel = new Paragraph();
    private final Div readinessWrap = new Div();
    private final AiInsightCard aiCard = new AiInsightCard("Analisis Anomali & Risiko Payroll");
    private final Div statsWrap = new Div();
    private final Grid<PayrollItem> itemsGrid = new Grid<>(PayrollItem.class, false);
    private final Grid<ItemComparison> compareGrid = new Grid<>(ItemComparison.class, false);
    private final Div summaryPanel = new Div();
    private final PageCard employeesPanel;
    private final PageCard comparePanel;
    private final PageCard filesPanel = new PageCard(new H2("Berkas & Ekspor Run"));

    private User actor;
    private PayrollRun currentRun;
    private int runId;

    public PayrollRunDetailView(
            PayrollUseCase payrollUseCase,
            ReportUseCase reportUseCase,
            AiAssistantUseCase aiAssistantUseCase,
            RiskReviewUseCase riskReviewUseCase,
            ReadinessAdvisorUseCase readinessAdvisorUseCase,
            DraftMessageUseCase draftMessageUseCase,
            ExecutiveReportUseCase executiveReportUseCase,
            PayslipDiffUseCase payslipDiffUseCase,
            CsvExporter csvExporter,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            AppConfig.AppSettings appSettings,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.payrollUseCase = payrollUseCase;
        this.reportUseCase = reportUseCase;
        this.aiAssistantUseCase = aiAssistantUseCase;
        this.riskReviewUseCase = riskReviewUseCase;
        this.readinessAdvisorUseCase = readinessAdvisorUseCase;
        this.draftMessageUseCase = draftMessageUseCase;
        this.executiveReportUseCase = executiveReportUseCase;
        this.payslipDiffUseCase = payslipDiffUseCase;
        this.csvExporter = csvExporter;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.appSettings = appSettings;
        this.presenter = presenter;
        this.clock = clock;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        headerWrap.setWidthFull();
        stepperWrap.setWidthFull();
        staleBanner.setWidthFull();
        progressCard.setWidthFull();
        readinessWrap.setWidthFull();
        statsWrap.setWidthFull();
        summaryPanel.setWidthFull();

        staleBanner.addClassName("pr-banner");
        staleBanner.addClassName("pr-banner-warn");
        staleBanner.setText("Data periode ini berubah sejak dihitung. Hitung ulang sebelum menyetujui.");
        staleBanner.setVisible(false);

        progressCard.addClassName("pr-card");
        progressBar.setMin(0);
        progressBar.setMax(1);
        progressLabel.getElement().setAttribute("aria-live", "polite");
        progressLabel.addClassName("pr-small");
        progressCard.add(progressLabel, progressBar);
        progressCard.setVisible(false);

        itemsGrid.addColumn(PayrollItem::getEmployeeNo).setHeader("Nomor").setAutoWidth(true);
        itemsGrid.addColumn(PayrollItem::getEmployeeName).setHeader("Nama Karyawan").setAutoWidth(true).setFlexGrow(1);
        itemsGrid.addColumn(i -> presenter.rupiah(i.getGrossIncome())).setHeader("Bruto").setAutoWidth(true);
        itemsGrid.addColumn(i -> presenter.rupiah(i.getTotalDeductions())).setHeader("Potongan").setAutoWidth(true);
        itemsGrid.addColumn(i -> presenter.rupiah(i.getPph21())).setHeader("PPh 21").setAutoWidth(true);
        itemsGrid.addColumn(i -> presenter.rupiah(i.getNetPay())).setHeader("Neto").setAutoWidth(true);
        itemsGrid.addComponentColumn(item -> {
            Button viewBtn = new Button("Lihat Slip",
                    e -> new PayslipDialog(appSettings.companyName(), currentRun, item, presenter,
                            aiAssistantUseCase, payslipDiffUseCase, actor).open());
            viewBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
            return viewBtn;
        }).setHeader("Slip").setAutoWidth(true);
        itemsGrid.setAllRowsVisible(true);

        compareGrid.addColumn(ItemComparison::employeeNo).setHeader("Nomor").setAutoWidth(true);
        compareGrid.addColumn(ItemComparison::employeeName).setHeader("Nama").setAutoWidth(true).setFlexGrow(1);
        compareGrid.addColumn(c -> presenter.rupiah(c.prevNet())).setHeader("Neto Lalu").setAutoWidth(true);
        compareGrid.addColumn(c -> presenter.rupiah(c.currNet())).setHeader("Neto Kini").setAutoWidth(true);
        compareGrid.addColumn(c -> (c.delta() > 0 ? "+" : "") + presenter.rupiah(c.delta())).setHeader("Selisih").setAutoWidth(true);
        compareGrid.addComponentColumn(c -> c.flagged()
                ? StatusBadge.danger("Perubahan > 30% / Negatif")
                : StatusBadge.info("Normal")).setHeader("Catatan").setAutoWidth(true);
        compareGrid.setAllRowsVisible(true);

        employeesPanel = new PageCard(new H2("Daftar Slip Karyawan"), itemsGrid);
        comparePanel = new PageCard(new H2("Perbandingan vs Periode Sebelumnya"), compareGrid);

        Tab summaryTab = new Tab("Ringkasan");
        Tab empTab = new Tab("Karyawan");
        Tab compareTab = new Tab("Perbandingan");
        Tab filesTab = new Tab("Berkas");
        Tabs tabs = new Tabs(summaryTab, empTab, compareTab, filesTab);
        tabs.setWidthFull();
        tabs.addSelectedChangeListener(e -> {
            Tab sel = tabs.getSelectedTab();
            summaryPanel.setVisible(sel == summaryTab || sel == empTab);
            employeesPanel.setVisible(sel == summaryTab || sel == empTab);
            comparePanel.setVisible(sel == compareTab);
            filesPanel.setVisible(sel == filesTab);
        });
        comparePanel.setVisible(false);
        filesPanel.setVisible(false);

        add(headerWrap, stepperWrap, staleBanner, progressCard, readinessWrap, aiCard, statsWrap,
                tabs, summaryPanel, employeesPanel, comparePanel, filesPanel);
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        if (!isMockEnvironment()) {
            attachEvent.getUI().getPushConfiguration().setPushMode(PushMode.AUTOMATIC);
        }
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        if (!isMockEnvironment()) {
            detachEvent.getUI().getPushConfiguration().setPushMode(PushMode.DISABLED);
        }
        super.onDetach(detachEvent);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        try {
            runId = Integer.parseInt(event.getRouteParameters().get("id").orElse("0"));
            reloadRun();
        } catch (NumberFormatException | DomainException ex) {
            UiHelpers.notifyError("Run payroll tidak ditemukan.");
            event.forwardTo("payroll");
        }
    }

    private void reloadRun() {
        currentRun = payrollUseCase.getRun(actor, runId);
        List<PayrollItem> items = payrollUseCase.listItems(actor, runId);
        List<ReadinessIssue> readinessIssues = new ArrayList<>();
        if (!currentRun.getStatus().isLocked()) {
            readinessIssues.addAll(payrollUseCase.readiness(actor, currentRun.getPeriodYear(), currentRun.getPeriodMonth()));
            if (currentRun.getStatus() == RunStatus.CALCULATED) {
                readinessIssues.addAll(payrollUseCase.approvalChecks(actor, runId));
            }
        }

        headerWrap.removeAll();
        filesPanel.removeAll();
        filesPanel.add(new H2("Berkas & Ekspor Run"));
        List<Component> actions = new ArrayList<>();
        actions.add(StatusBadge.forRun(currentRun.getStatus()));

        if (actor.getRole().can(Permission.MANAGE_PAYROLL_RUN) && !currentRun.getStatus().isLocked()) {
            String calcLabel = currentRun.getStatus() == RunStatus.CALCULATED ? "Hitung ulang payroll" : "Hitung payroll";
            Button calcBtn = new Button(calcLabel);
            calcBtn.addClickListener(e -> startCalculation(calcBtn));
            calcBtn.setId("run-calculate");
            calcBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            actions.add(calcBtn);

            Button delBtn = new Button("Hapus Run", e -> confirmDelete());
            delBtn.addThemeVariants(ButtonVariant.LUMO_ERROR);
            actions.add(delBtn);
        }

        if (actor.getRole().can(Permission.APPROVE_PAYROLL) && currentRun.getStatus() == RunStatus.CALCULATED) {
            Button approveBtn = new Button("Setujui payroll", e -> openApproveDialog(items.size()));
            approveBtn.setId("run-approve");
            approveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            actions.add(approveBtn);

            Button rejectBtn = new Button("Tolak Run", e -> openRejectDialog());
            rejectBtn.setId("run-reject");
            rejectBtn.addThemeVariants(ButtonVariant.LUMO_ERROR);
            actions.add(rejectBtn);
        }

        if (actor.getRole().can(Permission.PAY_AND_EXPORT_BANK) && currentRun.getStatus() == RunStatus.APPROVED) {
            Button payBtn = new Button("Tandai Dibayar", e -> openMarkPaidDialog());
            payBtn.setId("run-pay");
            payBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            actions.add(payBtn);
        }

        if (actor.getRole().can(Permission.PAY_AND_EXPORT_BANK) && currentRun.getStatus().isLocked()) {
            String file = "transfer-bank-" + currentRun.getPeriodYear() + "-" + currentRun.getPeriodMonth() + ".csv";
            Component exportLink = UiHelpers.csvDownloadAnchor("Unduh Berkas Transfer", "report-export-bank", file,
                    () -> csvExporter.exportBankTransfer(reportUseCase.bankTransferRows(actor, runId)));
            actions.add(exportLink);
            filesPanel.add(new Paragraph("Berkas transfer bank CSV siap diunduh untuk periode ini."));
        } else {
            filesPanel.add(new Paragraph("Berkas transfer bank tersedia setelah run Disetujui atau Dibayar."));
        }

        if (actor.getRole().can(Permission.VIEW_PAYROLL_RESULTS)
                && (currentRun.getStatus() == RunStatus.CALCULATED || currentRun.getStatus() == RunStatus.APPROVED)) {
            Button aiAnalyzeBtn = new Button("Analisis Anomali (AI)", e -> runAiAnomalyAnalysis());
            aiAnalyzeBtn.setId("run-ai-analyze");
            aiAnalyzeBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
            actions.add(aiAnalyzeBtn);

            Button execBtn = new Button("Laporan Eksekutif (AI)", e -> openExecutiveReportDialog());
            execBtn.setId("run-exec-report");
            actions.add(execBtn);
        }

        aiCard.setVisible(false);

        String periodTitle = "Run Payroll " + presenter.periodLabel(currentRun.getPeriodYear(), currentRun.getPeriodMonth());
        headerWrap.add(new PageHeader(
                periodTitle,
                "Hari kerja: " + currentRun.getWorkingDays()
                        + (currentRun.getRejectReason() != null && !currentRun.getRejectReason().isBlank()
                        ? " | Alasan penolakan terakhir: " + currentRun.getRejectReason() : ""),
                actions.toArray(Component[]::new)
        ).withBreadcrumb("Run Payroll", PayrollRunsView.class, presenter.periodLabel(currentRun.getPeriodYear(), currentRun.getPeriodMonth())));

        stepperWrap.removeAll();
        stepperWrap.add(new RunStepper(currentRun.getStatus()));
        staleBanner.setVisible(currentRun.isStale() && !currentRun.getStatus().isLocked());

        readinessWrap.removeAll();
        if (!currentRun.getStatus().isLocked()) {
            readinessWrap.add(new ReadinessPanel(readinessIssues));
            if (!readinessIssues.isEmpty() && actor.getRole().can(Permission.MANAGE_PAYROLL_RUN)) {
                Button fixBtn = new Button("Perbaiki Kesiapan (AI)", e -> openReadinessAdvisorDialog());
                fixBtn.setId("run-readiness-ai");
                fixBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
                readinessWrap.add(fixBtn);
            }
        }

        statsWrap.removeAll();
        Div cards = new Div(
                new KpiCard("Karyawan", String.valueOf(items.size()), "Periode ini", null, true, List.of()),
                new KpiCard("Total Bruto", presenter.rupiah(currentRun.getTotalGross()), "Semua komponen pendapatan", null, true, List.of()),
                new KpiCard("Total Potongan", presenter.rupiah(currentRun.getTotalDeductions()), "Alpha & BPJS karyawan", null, true, List.of()),
                new KpiCard("Total PPh 21", presenter.rupiah(currentRun.getTotalPph21()), "Pajak periode ini", null, true, List.of()),
                new KpiCard("Total Neto", presenter.rupiah(currentRun.getTotalNet()), "Transfer ke karyawan", null, true, List.of()),
                new KpiCard("Biaya Perusahaan", presenter.rupiah(currentRun.getTotalEmployerCost()), "Bruto + iuran perusahaan", null, true, List.of())
        );
        cards.addClassName("pr-grid-cards");
        statsWrap.add(cards);

        summaryPanel.removeAll();
        if (!items.isEmpty()) {
            RiskReport risk = riskReviewUseCase.scoreOnly(actor, runId);
            Span scoreBadge = risk.totalScore() >= 30
                    ? StatusBadge.danger("Skor Risiko: " + risk.totalScore() + "/100")
                    : StatusBadge.info("Skor Risiko: " + risk.totalScore() + "/100");
            PageCard riskCard = new PageCard(new H2("Panel Risiko Run (Deterministik)"), scoreBadge, new Paragraph(risk.summaryNote()));
            for (RiskItem ri : risk.items().stream().limit(5).toList()) {
                riskCard.add(new Span(ri.employeeNo() + " [" + ri.severity() + "] " + ri.detail()));
            }
            summaryPanel.add(riskCard);
        }
        if (currentRun.getTotalGross() > 0) {
            summaryPanel.add(new PageCard(new WaterfallChart(
                    "Alur Komposisi Bruto ke Neto",
                    currentRun.getTotalGross(),
                    currentRun.getTotalDeductions(),
                    currentRun.getTotalPph21(),
                    currentRun.getTotalNet(),
                    presenter.compactRupiah(currentRun.getTotalGross()),
                    presenter.compactRupiah(currentRun.getTotalDeductions()),
                    presenter.compactRupiah(currentRun.getTotalPph21()),
                    presenter.compactRupiah(currentRun.getTotalNet())
            )));
        }

        itemsGrid.setItems(items);
        compareGrid.setItems(buildComparisons(items));
    }

    private List<ItemComparison> buildComparisons(List<PayrollItem> items) {
        int currKey = currentRun.getPeriodYear() * 12 + currentRun.getPeriodMonth();
        PayrollRun previous = payrollUseCase.listRuns(actor).stream()
                .filter(r -> r.getId() != runId && (r.getPeriodYear() * 12 + r.getPeriodMonth()) < currKey)
                .max(Comparator.comparingInt(r -> r.getPeriodYear() * 12 + r.getPeriodMonth()))
                .orElse(null);
        Map<String, PayrollItem> prevMap = previous == null
                ? Map.of()
                : payrollUseCase.listItems(actor, previous.getId()).stream()
                        .collect(Collectors.toMap(PayrollItem::getEmployeeNo, i -> i, (a, b) -> a));

        List<ItemComparison> list = new ArrayList<>();
        for (PayrollItem item : items) {
            PayrollItem prev = prevMap.get(item.getEmployeeNo());
            long prevNet = prev == null ? 0L : prev.getNetPay();
            long delta = item.getNetPay() - prevNet;
            boolean flagged = item.getNetPay() < 0
                    || (prev != null && prev.getGrossIncome() > 0
                    && Math.abs(item.getGrossIncome() - prev.getGrossIncome()) * 100L / prev.getGrossIncome() > 30L);
            list.add(new ItemComparison(item.getEmployeeNo(), item.getEmployeeName(), prevNet, item.getNetPay(), delta, flagged));
        }
        return list;
    }

    private void runAiAnomalyAnalysis() {
        try {
            RiskReviewUseCase.RiskReviewResult review = riskReviewUseCase.analyzeWithNarrative(actor, runId);
            aiCard.showResult("Ulasan Risiko Run (Skor " + review.report().totalScore() + "/100)", review.aiNarrative());
        } catch (DomainException ex) {
            aiCard.showDisabledOrError(ex.getMessage());
        }
    }

    private void openReadinessAdvisorDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Rekomendasi Perbaikan Kesiapan (AI)");
        d.setWidth("min(680px, 95vw)");
        VerticalLayout body = new VerticalLayout();
        try {
            ReadinessAdvisorUseCase.ReadinessAdvice advice = readinessAdvisorUseCase.advise(
                    actor, currentRun.getPeriodYear(), currentRun.getPeriodMonth());
            body.add(new MarkdownView(advice.aiSummary()));
            for (ReadinessAdvisorUseCase.ActionableIssue ai : advice.issues()) {
                Button jump = new Button(ai.routeLabel(), ev -> {
                    d.close();
                    getUI().ifPresent(ui -> ui.navigate(ai.targetRoute()));
                });
                HorizontalLayout row = new HorizontalLayout(StatusBadge.forSeverity(ai.issue().severity()),
                        new Span(ai.issue().message()), jump);
                row.setAlignItems(Alignment.CENTER);
                body.add(row);
            }
        } catch (DomainException ex) {
            body.add(new Paragraph(ex.getMessage()));
        }
        d.add(body);
        d.getFooter().add(new Button("Tutup", e -> d.close()));
        d.open();
    }

    private void openExecutiveReportDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Laporan Eksekutif Bulanan (AI)");
        d.setWidth("min(760px, 95vw)");
        try {
            ExecutiveReportUseCase.ExecutiveReportResult res = executiveReportUseCase.generate(actor, runId);
            d.add(
                    res.numbersVerified() ? StatusBadge.info("Angka terverifikasi") : StatusBadge.danger("Perlu dicek"),
                    new MarkdownView(res.narrative())
            );
        } catch (DomainException ex) {
            d.add(new Paragraph(ex.getMessage()));
        }
        Button printBtn = new Button("Cetak", e -> getUI().ifPresent(ui -> ui.getPage().executeJs("window.print()")));
        printBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(new Button("Tutup", e -> d.close()), printBtn);
        d.open();
    }

    private void startCalculation(Button calcBtn) {
        calcBtn.setEnabled(false);
        UI ui = UI.getCurrent();
        if (ui == null || isMockEnvironment()) {
            try {
                payrollUseCase.calculate(actor, runId, null);
                UiHelpers.notifySuccess("Perhitungan payroll selesai.");
                reloadRun();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
                calcBtn.setEnabled(true);
            }
            return;
        }

        progressBar.setValue(0);
        progressLabel.setText("Memulai penghitungan payroll...");
        progressCard.setVisible(true);

        CompletableFuture.runAsync(() -> {
            try {
                payrollUseCase.calculate(actor, runId, (done, total) -> ui.access(() -> {
                    progressBar.setValue(total <= 0 ? 1.0 : (double) done / total);
                    progressLabel.setText("Menghitung " + done + " dari " + total + " karyawan...");
                }));
                ui.access(() -> {
                    progressCard.setVisible(false);
                    UiHelpers.notifySuccess("Perhitungan payroll selesai.");
                    reloadRun();
                });
            } catch (DomainException ex) {
                ui.access(() -> {
                    progressCard.setVisible(false);
                    calcBtn.setEnabled(true);
                    UiHelpers.notifyError(ex.getMessage());
                });
            }
        });
    }

    private void openApproveDialog(int employeeCount) {
        String period = presenter.periodLabel(currentRun.getPeriodYear(), currentRun.getPeriodMonth());
        String summary = "Anda akan menyetujui payroll " + period
                + " untuk " + employeeCount + " karyawan dengan total neto "
                + presenter.rupiah(currentRun.getTotalNet()) + ".";
        new ConfirmActionDialog(
                "Setujui Payroll",
                summary,
                "Setujui payroll",
                false,
                null,
                () -> {
                    try {
                        payrollUseCase.approve(actor, runId, currentRun.getVersion());
                        UiHelpers.notifySuccess("Payroll " + period + " disetujui.");
                        reloadRun();
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                        reloadRun();
                    }
                }
        ).open();
    }

    private void openRejectDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Tolak Run Payroll");
        TextArea reasonArea = new TextArea("Alasan Penolakan (minimal 5 karakter)");
        reasonArea.setWidthFull();
        Button draftBtn = new Button("Bantu Susun Alasan (AI)", e -> {
            try {
                reasonArea.setValue(draftMessageUseCase.generate(actor, DraftMessageUseCase.DraftKind.REJECT_REASON, runId));
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        draftBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST, ButtonVariant.LUMO_SMALL);
        d.add(new VerticalLayout(reasonArea, draftBtn));
        Button cancel = new Button("Batal", e -> d.close());
        Button confirm = new Button("Tolak & Kembalikan ke Draf", e -> {
            try {
                payrollUseCase.reject(actor, runId, currentRun.getVersion(), reasonArea.getValue());
                d.close();
                UiHelpers.notifySuccess("Run dikembalikan ke Draf.");
                reloadRun();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_ERROR);
        d.getFooter().add(cancel, confirm);
        d.open();
    }

    private void openMarkPaidDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Tandai Payroll Dibayar");
        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);

        List<BankMismatchWarning> mismatches = payrollUseCase.previewBankMismatches(actor, runId);
        if (!mismatches.isEmpty()) {
            Div warnBox = new Div();
            warnBox.addClassName("pr-banner");
            warnBox.addClassName("pr-banner-warn");
            warnBox.setText("Perhatian: terdapat " + mismatches.size()
                    + " karyawan yang rekeningnya berubah setelah snapshot dihitung.");
            content.add(warnBox);
        }

        DatePicker paidDate = new DatePicker("Tanggal Pembayaran");
        paidDate.setValue(LocalDate.now(clock));
        Checkbox checked = new Checkbox("Saya sudah memeriksa berkas transfer dan nominal pembayaran.");
        Button confirm = new Button("Konfirmasi Dibayar");
        confirm.setEnabled(false);
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        checked.addValueChangeListener(e -> confirm.setEnabled(Boolean.TRUE.equals(e.getValue())));

        confirm.addClickListener(e -> {
            try {
                payrollUseCase.markPaid(actor, runId, currentRun.getVersion(), paidDate.getValue());
                d.close();
                String period = presenter.periodLabel(currentRun.getPeriodYear(), currentRun.getPeriodMonth());
                UiHelpers.notifySuccess("Payroll " + period + " ditandai sudah dibayar. Slip tersedia bagi karyawan.");
                reloadRun();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });

        content.add(paidDate, checked);
        d.add(content);
        d.getFooter().add(new Button("Batal", e -> d.close()), confirm);
        d.open();
    }

    private void confirmDelete() {
        new ConfirmActionDialog(
                "Hapus Run Payroll",
                "Yakin menghapus run periode "
                        + presenter.periodLabel(currentRun.getPeriodYear(), currentRun.getPeriodMonth()) + "?",
                "Hapus Run",
                true,
                null,
                () -> {
                    try {
                        payrollUseCase.deleteRun(actor, runId);
                        UiHelpers.notifySuccess("Run payroll dihapus.");
                        getUI().ifPresent(ui -> ui.navigate("payroll"));
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                    }
                }
        ).open();
    }

    private static boolean isMockEnvironment() {
        VaadinService service = VaadinService.getCurrent();
        for (Class<?> cls = service == null ? null : service.getClass(); cls != null; cls = cls.getSuperclass()) {
            if (cls.getName().contains("Mock")) {
                return true;
            }
        }
        return service == null;
    }
}
