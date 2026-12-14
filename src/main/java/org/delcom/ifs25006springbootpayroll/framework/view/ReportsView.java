package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.export.CsvExporter;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.BpjsRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.model.DepartmentSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.PeriodSummary;
import org.delcom.ifs25006springbootpayroll.domain.model.PphRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.DonutChart;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.KpiCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MarkdownView;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.DraftMessageUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ForecastUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ReportUseCase;

import java.util.List;

/**
 * Laporan rekap penggajian per periode, departemen, BPJS, PPh 21, simulasi biaya, dan draf komunikasi.
 */
@Route(value = "reports", layout = MainLayout.class)
@PageTitle("Laporan - Sistem Penggajian")
public class ReportsView extends VerticalLayout implements BeforeEnterObserver {

    private final ReportUseCase reportUseCase;
    private final PayrollUseCase payrollUseCase;
    private final ForecastUseCase forecastUseCase;
    private final DraftMessageUseCase draftMessageUseCase;
    private final CsvExporter csvExporter;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;

    private final ComboBox<PayrollRun> runSelect = new ComboBox<>("Pilih Periode Run");
    private final HorizontalLayout exportBar = new HorizontalLayout();
    private final Tabs tabs = new Tabs(
            new Tab("Rekap Periode"),
            new Tab("Per Departemen"),
            new Tab("BPJS"),
            new Tab("PPh 21"),
            new Tab("Simulasi Biaya")
    );
    private final Div contentWrap = new Div();
    private final EmptyState emptyState = new EmptyState(
            "Belum ada laporan",
            "Pilih run payroll yang sudah dihitung untuk melihat rekapitulasi laporan.",
            null
    );
    private User actor;

    public ReportsView(
            ReportUseCase reportUseCase,
            PayrollUseCase payrollUseCase,
            ForecastUseCase forecastUseCase,
            DraftMessageUseCase draftMessageUseCase,
            CsvExporter csvExporter,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter
    ) {
        this.reportUseCase = reportUseCase;
        this.payrollUseCase = payrollUseCase;
        this.forecastUseCase = forecastUseCase;
        this.draftMessageUseCase = draftMessageUseCase;
        this.csvExporter = csvExporter;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        add(new PageHeader("Laporan Payroll", "Rekapitulasi biaya gaji, BPJS, PPh 21, simulasi anggaran, dan ekspor CSV."));

        runSelect.setItemLabelGenerator(r -> presenter.periodLabel(r.getPeriodYear(), r.getPeriodMonth())
                + " (" + presenter.statusLabel(r.getStatus()) + ")");
        runSelect.addValueChangeListener(e -> renderReport());
        tabs.addSelectedChangeListener(e -> renderReport());

        HorizontalLayout bar = new HorizontalLayout(runSelect, exportBar);
        bar.setAlignItems(Alignment.END);
        bar.setWidthFull();
        bar.getStyle().set("flex-wrap", "wrap");

        contentWrap.setWidthFull();
        add(new PageCard(bar, tabs, contentWrap, emptyState));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        List<PayrollRun> runs = payrollUseCase.listRuns(actor);
        runSelect.setItems(runs);
        if (!runs.isEmpty()) {
            runSelect.setValue(runs.getFirst());
        }
        renderReport();
    }

    private void renderReport() {
        contentWrap.removeAll();
        exportBar.removeAll();
        PayrollRun run = runSelect.getValue();
        if (actor == null || run == null) {
            emptyState.setVisible(true);
            return;
        }
        emptyState.setVisible(false);
        int runId = run.getId();
        String suffix = run.getPeriodYear() + "-" + run.getPeriodMonth() + ".csv";

        exportBar.add(UiHelpers.csvDownloadAnchor("Ekspor BPJS CSV", "report-export-bpjs", "rekap-bpjs-" + suffix,
                () -> csvExporter.exportBpjsRecap(reportUseCase.bpjsRecap(actor, runId))));
        exportBar.add(UiHelpers.csvDownloadAnchor("Ekspor PPh 21 CSV", "report-export-pph", "rekap-pph21-" + suffix,
                () -> csvExporter.exportPphRecap(reportUseCase.pphRecap(actor, runId))));
        if (actor.getRole().can(Permission.PAY_AND_EXPORT_BANK) && run.getStatus().isLocked()) {
            exportBar.add(UiHelpers.csvDownloadAnchor("Ekspor Transfer Bank CSV", "report-export-bank", "transfer-bank-" + suffix,
                    () -> csvExporter.exportBankTransfer(reportUseCase.bankTransferRows(actor, runId))));
        }
        Button draftBtn = new Button("Draf Pengumuman (AI)", e -> openDraftDialog(runId));
        draftBtn.setId("report-ai-draft");
        draftBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        exportBar.add(draftBtn);

        switch (tabs.getSelectedIndex()) {
            case 0 -> renderPeriodTab(runId);
            case 1 -> renderDepartmentTab(runId);
            case 2 -> renderBpjsTab(runId);
            case 3 -> renderPphTab(runId);
            case 4 -> renderForecastTab();
            default -> renderPeriodTab(runId);
        }
    }

    private void renderForecastTab() {
        IntegerField countField = new IntegerField("Tambah Karyawan");
        countField.setValue(5);
        countField.setMin(1);
        IntegerField salaryField = new IntegerField("Gaji Pokok/Bln (Rp)");
        salaryField.setValue(8_000_000);
        salaryField.setMin(1_000_000);
        Select<PtkpStatus> ptkpSelect = new Select<>();
        ptkpSelect.setLabel("PTKP");
        ptkpSelect.setItems(PtkpStatus.values());
        ptkpSelect.setValue(PtkpStatus.K0);
        IntegerField monthsField = new IntegerField("Proyeksi (Bulan)");
        monthsField.setValue(6);
        monthsField.setMin(1);
        monthsField.setMax(12);
        Checkbox thrBox = new Checkbox("Sertakan THR 1 bulan", true);
        Checkbox aiBox = new Checkbox("Tambah narasi AI", false);

        Div outWrap = new Div();
        outWrap.setWidthFull();
        Button runSim = new Button("Hitung Simulasi", e -> {
            outWrap.removeAll();
            try {
                ForecastUseCase.ForecastResult res = forecastUseCase.simulateHire(
                        actor,
                        "Rekrutmen Baru",
                        countField.getValue() == null ? 1 : countField.getValue(),
                        salaryField.getValue() == null ? 5_000_000L : salaryField.getValue(),
                        ptkpSelect.getValue(),
                        monthsField.getValue() == null ? 6 : monthsField.getValue(),
                        Boolean.TRUE.equals(thrBox.getValue()),
                        Boolean.TRUE.equals(aiBox.getValue())
                );
                Div cards = new Div(
                        new KpiCard("Biaya Perusahaan / Bln", presenter.rupiah(res.scenario().monthlyEmployerCost()), "Simulasi deterministik", null, true, List.of()),
                        new KpiCard("PPh 21 / Bln", presenter.rupiah(res.scenario().monthlyPph21()), res.scenario().employeeCount() + " karyawan", null, true, List.of()),
                        new KpiCard("Total Proyeksi " + res.scenario().months() + " Bln", presenter.rupiah(res.scenario().projectedTotalCost()), "Termasuk asumsi THR", null, true, List.of())
                );
                cards.addClassName("pr-grid-cards");
                outWrap.add(cards);
                if (!res.aiCommentary().isBlank()) {
                    outWrap.add(new MarkdownView(res.aiCommentary()));
                }
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        runSim.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout form = new HorizontalLayout(countField, salaryField, ptkpSelect, monthsField, thrBox, aiBox, runSim);
        form.setAlignItems(Alignment.END);
        form.getStyle().set("flex-wrap", "wrap");
        contentWrap.add(form, outWrap);
    }

    private void openDraftDialog(int runId) {
        Dialog d = new Dialog();
        d.setHeaderTitle("Draf Pengumuman Payroll (AI)");
        d.setWidth("min(680px, 95vw)");
        TextArea area = new TextArea("Draf (dapat disunting sebelum disalin)");
        area.setWidthFull();
        area.setMinHeight("220px");
        try {
            area.setValue(draftMessageUseCase.generate(actor, DraftMessageUseCase.DraftKind.ANNOUNCEMENT, runId));
        } catch (DomainException ex) {
            area.setValue(ex.getMessage());
        }
        d.add(area);
        d.getFooter().add(new Button("Tutup", e -> d.close()));
        d.open();
    }

    private void renderPeriodTab(int runId) {
        PeriodSummary s = reportUseCase.periodSummary(actor, runId);
        Div cards = new Div(
                new StatCard("Jumlah Karyawan", String.valueOf(s.employeeCount()), presenter.statusLabel(s.status())),
                new StatCard("Total Bruto", presenter.rupiah(s.totalGross()), presenter.periodLabel(s.year(), s.month())),
                new StatCard("Total Potongan", presenter.rupiah(s.totalDeductions()), "Iuran karyawan & alpha"),
                new StatCard("Total PPh 21", presenter.rupiah(s.totalPph21()), "Pajak penghasilan"),
                new StatCard("Total Neto", presenter.rupiah(s.totalNet()), "Dibayarkan ke karyawan"),
                new StatCard("Biaya Perusahaan", presenter.rupiah(s.totalEmployerCost()), "Bruto + iuran pemberi kerja")
        );
        cards.addClassName("pr-grid-cards");
        DonutChart chart = new DonutChart(
                "Komposisi Biaya Payroll",
                presenter.compactRupiah(s.totalGross()),
                List.of(
                        new DonutChart.Slice("Gaji Bersih (Neto)", Math.max(0L, s.totalNet()),
                                presenter.rupiah(s.totalNet()), "var(--pr-primary)"),
                        new DonutChart.Slice("Potongan & Iuran Karyawan", Math.max(0L, s.totalDeductions()),
                                presenter.rupiah(s.totalDeductions()), "var(--pr-status-calc-fg)"),
                        new DonutChart.Slice("PPh 21", Math.max(0L, s.totalPph21()),
                                presenter.rupiah(s.totalPph21()), "var(--pr-status-approved-fg)")
                )
        );
        chart.getStyle().set("margin-top", "1rem");
        contentWrap.add(cards, chart);
    }

    private void renderDepartmentTab(int runId) {
        List<DepartmentSummary> rows = reportUseCase.departmentSummary(actor, runId);
        Grid<DepartmentSummary> g = new Grid<>(DepartmentSummary.class, false);
        var deptCol = g.addColumn(DepartmentSummary::departmentName).setHeader("Departemen").setAutoWidth(true).setFlexGrow(1);
        var empCol = g.addColumn(DepartmentSummary::employeeCount).setHeader("Karyawan").setAutoWidth(true);
        var grossCol = g.addColumn(r -> presenter.rupiah(r.totalGross())).setHeader("Bruto").setAutoWidth(true);
        var pphCol = g.addColumn(r -> presenter.rupiah(r.totalPph21())).setHeader("PPh 21").setAutoWidth(true);
        var netCol = g.addColumn(r -> presenter.rupiah(r.totalNet())).setHeader("Neto").setAutoWidth(true);
        var erCol = g.addColumn(r -> presenter.rupiah(r.totalEmployerCost())).setHeader("Biaya Perusahaan").setAutoWidth(true);
        deptCol.setFooter("Total");
        empCol.setFooter(String.valueOf(rows.stream().mapToInt(DepartmentSummary::employeeCount).sum()));
        grossCol.setFooter(presenter.rupiah(rows.stream().mapToLong(DepartmentSummary::totalGross).sum()));
        pphCol.setFooter(presenter.rupiah(rows.stream().mapToLong(DepartmentSummary::totalPph21).sum()));
        netCol.setFooter(presenter.rupiah(rows.stream().mapToLong(DepartmentSummary::totalNet).sum()));
        erCol.setFooter(presenter.rupiah(rows.stream().mapToLong(DepartmentSummary::totalEmployerCost).sum()));
        g.setItems(rows);
        g.setAllRowsVisible(true);
        contentWrap.add(g);
    }

    private void renderBpjsTab(int runId) {
        List<BpjsRecapRow> rows = reportUseCase.bpjsRecap(actor, runId);
        Grid<BpjsRecapRow> g = new Grid<>(BpjsRecapRow.class, false);
        var noCol = g.addColumn(BpjsRecapRow::employeeNo).setHeader("Nomor").setAutoWidth(true);
        g.addColumn(BpjsRecapRow::employeeName).setHeader("Nama").setAutoWidth(true);
        var kesCol = g.addColumn(r -> presenter.rupiah(r.kesEmp() + r.kesEr())).setHeader("BPJS Kes (Total)").setAutoWidth(true);
        var jhtCol = g.addColumn(r -> presenter.rupiah(r.jhtEmp() + r.jhtEr())).setHeader("JHT (Total)").setAutoWidth(true);
        var jpCol = g.addColumn(r -> presenter.rupiah(r.jpEmp() + r.jpEr())).setHeader("JP (Total)").setAutoWidth(true);
        var jkkCol = g.addColumn(r -> presenter.rupiah(r.jkkEr())).setHeader("JKK").setAutoWidth(true);
        var jkmCol = g.addColumn(r -> presenter.rupiah(r.jkmEr())).setHeader("JKM").setAutoWidth(true);
        noCol.setFooter("Total");
        kesCol.setFooter(presenter.rupiah(rows.stream().mapToLong(r -> r.kesEmp() + r.kesEr()).sum()));
        jhtCol.setFooter(presenter.rupiah(rows.stream().mapToLong(r -> r.jhtEmp() + r.jhtEr()).sum()));
        jpCol.setFooter(presenter.rupiah(rows.stream().mapToLong(r -> r.jpEmp() + r.jpEr()).sum()));
        jkkCol.setFooter(presenter.rupiah(rows.stream().mapToLong(BpjsRecapRow::jkkEr).sum()));
        jkmCol.setFooter(presenter.rupiah(rows.stream().mapToLong(BpjsRecapRow::jkmEr).sum()));
        g.setItems(rows);
        g.setAllRowsVisible(true);
        contentWrap.add(g);
    }

    private void renderPphTab(int runId) {
        List<PphRecapRow> rows = reportUseCase.pphRecap(actor, runId);
        Grid<PphRecapRow> g = new Grid<>(PphRecapRow.class, false);
        var noCol = g.addColumn(PphRecapRow::employeeNo).setHeader("Nomor").setAutoWidth(true);
        g.addColumn(PphRecapRow::employeeName).setHeader("Nama").setAutoWidth(true);
        g.addColumn(PphRecapRow::ptkpLabel).setHeader("PTKP").setAutoWidth(true);
        g.addColumn(r -> r.hasNpwp() ? "Ya" : "Tidak").setHeader("NPWP").setAutoWidth(true);
        g.addColumn(r -> presenter.taxMethodLabel(r.taxMethod())).setHeader("Metode").setAutoWidth(true);
        var grossCol = g.addColumn(r -> presenter.rupiah(r.grossIncome())).setHeader("Bruto").setAutoWidth(true);
        var pphCol = g.addColumn(r -> presenter.rupiah(r.pph21())).setHeader("PPh 21").setAutoWidth(true);
        noCol.setFooter("Total");
        grossCol.setFooter(presenter.rupiah(rows.stream().mapToLong(PphRecapRow::grossIncome).sum()));
        pphCol.setFooter(presenter.rupiah(rows.stream().mapToLong(PphRecapRow::pph21).sum()));
        g.setItems(rows);
        g.setAllRowsVisible(true);
        contentWrap.add(g);
    }
}
