package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.KpiCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MiniBarChart;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.RingProgress;
import org.delcom.ifs25006springbootpayroll.framework.view.component.RunStepper;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.WaterfallChart;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Beranda aplikasi modern berbasis peran dengan KPI delta, sparkline, kesiapan cincin, waterfall, dan wallet slip.
 */
@Route(value = "", layout = MainLayout.class)
@PageTitle("Beranda - Sistem Penggajian")
public class DashboardView extends VerticalLayout implements BeforeEnterObserver {

    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final EmployeeUseCase employeeUseCase;
    private final PayrollUseCase payrollUseCase;
    private final PayslipUseCase payslipUseCase;
    private final PayrollPresenter presenter;
    private final Clock clock;

    public DashboardView(
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            EmployeeUseCase employeeUseCase,
            PayrollUseCase payrollUseCase,
            PayslipUseCase payslipUseCase,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.employeeUseCase = employeeUseCase;
        this.payrollUseCase = payrollUseCase;
        this.payslipUseCase = payslipUseCase;
        this.presenter = presenter;
        this.clock = clock;

        setPadding(false);
        setSpacing(true);
        setWidthFull();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        User user = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (user == null || user.isMustChangePassword()) {
            return;
        }
        add(new PageHeader(
                "Selamat datang, " + user.getFullName(),
                "Peran aktif: " + presenter.roleLabel(user.getRole()) + " · Ringkasan periode berjalan"
        ));
        switch (user.getRole()) {
            case HR -> buildHrDashboard(user);
            case FINANCE -> buildFinanceDashboard(user);
            case EMPLOYEE -> buildEmployeeDashboard(user);
            case ADMIN -> buildAdminDashboard();
        }
    }

    private void buildHrDashboard(User hr) {
        long activeEmployees = employeeUseCase.count(hr, new EmployeeFilter(null, null, EmployeeStatus.ACTIVE));
        YearMonth currentYm = YearMonth.now(clock);
        List<ReadinessIssue> issues = payrollUseCase.readiness(hr, currentYm.getYear(), currentYm.getMonthValue());
        long errors = issues.stream().filter(i -> i.severity() == Severity.ERROR).count();
        long warns = issues.stream().filter(i -> i.severity() == Severity.WARNING).count();
        int readinessPct = errors == 0 && warns == 0 ? 100 : Math.max(10, 100 - (int) (errors * 25 + warns * 10));

        List<PayrollRun> runs = payrollUseCase.listRuns(hr);
        PayrollRun latestRun = runs.isEmpty() ? null : runs.getFirst();
        PayrollRun prevRun = runs.size() > 1 ? runs.get(1) : null;
        List<Long> netSpark = sparkSeries(runs, false);
        DeltaInfo netDelta = computeDelta(
                latestRun == null ? 0L : latestRun.getTotalNet(),
                prevRun == null ? 0L : prevRun.getTotalNet()
        );

        Div stats = new Div(
                new KpiCard("Karyawan Aktif", String.valueOf(activeEmployees), "Terdaftar periode ini", null, true, List.of()),
                new KpiCard("Kesiapan Periode", readinessPct + "%", errors + " blokir, " + warns + " peringatan",
                        errors == 0 ? "Siap" : "Perlu cek", errors == 0, List.of()),
                new KpiCard("Total Neto Terakhir",
                        latestRun == null ? "-" : presenter.compactRupiah(latestRun.getTotalNet()),
                        latestRun == null ? "Belum ada run" : presenter.periodLabel(latestRun.getPeriodYear(), latestRun.getPeriodMonth()),
                        netDelta.text(), netDelta.positive(), netSpark),
                new KpiCard("Status Run Terakhir",
                        latestRun == null ? "Belum ada" : presenter.statusLabel(latestRun.getStatus()),
                        latestRun == null ? "Buat run di menu Run Payroll" : presenter.periodLabel(latestRun.getPeriodYear(), latestRun.getPeriodMonth()),
                        null, true, List.of())
        );
        stats.addClassName("pr-grid-4");
        stats.setWidthFull();
        add(stats);

        Button attBtn = new Button("Lengkapi Absensi", e -> getUI().ifPresent(ui -> ui.navigate("attendance")));
        Button empBtn = new Button("Cek Data Karyawan", e -> getUI().ifPresent(ui -> ui.navigate("employees")));
        HorizontalLayout taskBtns = new HorizontalLayout(attBtn, empBtn);
        taskBtns.setSpacing(true);
        taskBtns.getStyle().set("flex-wrap", "wrap");

        PageCard readinessCard = new PageCard(
                new H2("Tugas Hari Ini & Kesiapan " + presenter.periodLabel(currentYm.getYear(), currentYm.getMonthValue())),
                new RingProgress("Kesiapan Payroll", readinessPct),
                new Paragraph(errors == 0
                        ? "Seluruh syarat wajib terpenuhi. Anda dapat menghitung atau meninjau run."
                        : "Terdapat " + errors + " blokir dan " + warns + " peringatan sebelum run siap dihitung."),
                taskBtns
        );

        if (latestRun != null) {
            Button detailBtn = new Button("Buka Detail Run",
                    e -> getUI().ifPresent(ui -> ui.navigate("payroll/" + latestRun.getId())));
            detailBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            PageCard progressCard = new PageCard(
                    new H2("Progres Run " + presenter.periodLabel(latestRun.getPeriodYear(), latestRun.getPeriodMonth())),
                    new RunStepper(latestRun.getStatus()),
                    detailBtn
            );
            Div topGrid = new Div(readinessCard, progressCard);
            topGrid.addClassName("pr-grid-2");
            topGrid.setWidthFull();
            add(topGrid);
            add(new PageCard(buildNetTrendChart("Tren Total Neto & Biaya Payroll", runs)));
            add(buildRunTimelineCard(runs));
        } else {
            add(readinessCard);
        }

        List<Employee> expiring = employeeUseCase.findExpiringContracts(hr, 30);
        if (!expiring.isEmpty()) {
            PageCard expCard = new PageCard(new H2("Kontrak Berakhir dalam 30 Hari"));
            for (Employee emp : expiring) {
                Paragraph p = new Paragraph(emp.getEmployeeNo() + " - " + emp.getFullName()
                        + " (akhir kontrak: " + presenter.date(emp.getEndDate()) + ")");
                expCard.add(p);
            }
            add(expCard);
        }
    }

    private void buildFinanceDashboard(User finance) {
        List<PayrollRun> runs = payrollUseCase.listRuns(finance);
        long waitingApproval = runs.stream().filter(r -> r.getStatus() == RunStatus.CALCULATED).count();
        long readyToPay = runs.stream().filter(r -> r.getStatus() == RunStatus.APPROVED).count();
        PayrollRun latest = runs.isEmpty() ? null : runs.getFirst();
        PayrollRun prev = runs.size() > 1 ? runs.get(1) : null;
        DeltaInfo costDelta = computeDelta(
                latest == null ? 0L : latest.getTotalEmployerCost(),
                prev == null ? 0L : prev.getTotalEmployerCost()
        );
        List<Long> costSpark = sparkSeries(runs, true);

        Div stats = new Div(
                new KpiCard("Menunggu Persetujuan", String.valueOf(waitingApproval), "Run berstatus Terhitung",
                        waitingApproval > 0 ? "Perlu aksi" : "Bersih", waitingApproval == 0, List.of()),
                new KpiCard("Siap Dibayarkan", String.valueOf(readyToPay), "Run berstatus Disetujui", null, true, List.of()),
                new KpiCard("Total Neto Terakhir",
                        latest == null ? "-" : presenter.compactRupiah(latest.getTotalNet()),
                        latest == null ? "Belum ada run" : presenter.periodLabel(latest.getPeriodYear(), latest.getPeriodMonth()),
                        null, true, List.of()),
                new KpiCard("Total Biaya Perusahaan",
                        latest == null ? "-" : presenter.compactRupiah(latest.getTotalEmployerCost()),
                        latest == null ? "-" : "PPh 21: " + presenter.compactRupiah(latest.getTotalPph21()),
                        costDelta.text(), costDelta.positive(), costSpark)
        );
        stats.addClassName("pr-grid-4");
        stats.setWidthFull();
        add(stats);

        List<PayrollRun> pendingRuns = runs.stream().filter(r -> r.getStatus() == RunStatus.CALCULATED).toList();
        if (!pendingRuns.isEmpty()) {
            PayrollRun firstPending = pendingRuns.getFirst();
            Button reviewBtn = new Button("Tinjau & Setujui Sekarang",
                    e -> getUI().ifPresent(ui -> ui.navigate("payroll/" + firstPending.getId())));
            reviewBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            add(new PageCard(
                    new H2("Perlu Persetujuan Finance"),
                    new Paragraph("Run periode " + presenter.periodLabel(firstPending.getPeriodYear(), firstPending.getPeriodMonth())
                            + " menunggu pemeriksaan dan persetujuan dengan total neto "
                            + presenter.rupiah(firstPending.getTotalNet()) + "."),
                    reviewBtn
            ));
        }

        PageCard actionCard = new PageCard(new H2("Daftar Run Terbaru"));
        if (runs.isEmpty()) {
            actionCard.add(new EmptyState("Belum ada run payroll", "HR belum membuat run payroll untuk periode ini.", null));
        } else {
            for (PayrollRun r : runs.stream().limit(5).toList()) {
                Button btn = new Button(presenter.periodLabel(r.getPeriodYear(), r.getPeriodMonth())
                        + " - " + presenter.statusLabel(r.getStatus())
                        + " (" + presenter.rupiah(r.getTotalNet()) + ")",
                        e -> getUI().ifPresent(ui -> ui.navigate("payroll/" + r.getId())));
                btn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
                actionCard.add(StatusBadge.forRun(r.getStatus()), btn);
            }
        }
        add(actionCard);
        if (latest != null && latest.getTotalGross() > 0) {
            add(new PageCard(new WaterfallChart(
                    "Komposisi Run " + presenter.periodLabel(latest.getPeriodYear(), latest.getPeriodMonth()),
                    latest.getTotalGross(),
                    latest.getTotalDeductions(),
                    latest.getTotalPph21(),
                    latest.getTotalNet(),
                    presenter.compactRupiah(latest.getTotalGross()),
                    presenter.compactRupiah(latest.getTotalDeductions()),
                    presenter.compactRupiah(latest.getTotalPph21()),
                    presenter.compactRupiah(latest.getTotalNet())
            )));
        }
        if (!runs.isEmpty()) {
            add(new PageCard(buildNetTrendChart("Tren Total Biaya Perusahaan", runs)));
        }
    }

    private void buildEmployeeDashboard(User employee) {
        int currentYear = LocalDate.now(clock).getYear();
        YtdSummary ytd = payslipUseCase.ytdSummary(employee, currentYear);
        List<PayslipUseCase.PayslipEntry> slips = payslipUseCase.mySlips(employee);

        if (!slips.isEmpty()) {
            PayslipUseCase.PayslipEntry latest = slips.getFirst();
            Div wallet = new Div();
            wallet.addClassName("pr-wallet-card");
            wallet.setWidthFull();
            Div meta = new Div();
            meta.addClassName("pr-wallet-meta");
            H2 periodTitle = new H2("Gaji Bersih · " + presenter.periodLabel(latest.run().getPeriodYear(), latest.run().getPeriodMonth()));
            Span amount = new Span(presenter.rupiah(latest.item().getNetPay()));
            amount.addClassName("pr-wallet-amount");
            Paragraph sub = new Paragraph("Dibayar pada " + presenter.dateTime(latest.run().getPaidAt())
                    + " · PPh 21: " + presenter.rupiah(latest.item().getPph21()));
            sub.addClassName("pr-wallet-sub");
            meta.add(periodTitle, amount, sub);

            Div walletActions = new Div();
            walletActions.addClassName("pr-wallet-actions");
            Button openBtn = new Button("Buka Slip Saya", e -> getUI().ifPresent(ui -> ui.navigate("my-payslips")));
            openBtn.getStyle().set("background-color", "#FFFFFF").set("color", "#1E1B4B").set("font-weight", "600");
            walletActions.add(openBtn);
            wallet.add(meta, walletActions);
            add(wallet);
        }

        List<Long> slipSpark = new ArrayList<>(slips.stream().limit(12).map(s -> s.item().getNetPay()).toList());
        Collections.reverse(slipSpark);

        Div stats = new Div(
                new KpiCard("Bruto Tahun " + currentYear, presenter.rupiah(ytd.totalGross()), ytd.paidMonths() + " bulan dibayar", null, true, List.of()),
                new KpiCard("PPh 21 Tahun " + currentYear, presenter.rupiah(ytd.totalPph21()), "Akumulasi pemotongan", null, true, List.of()),
                new KpiCard("Iuran BPJS Karyawan", presenter.rupiah(ytd.totalBpjsEmp()), "Kesehatan, JHT, JP", null, true, List.of()),
                new KpiCard("Total Diterima (Neto)", presenter.rupiah(ytd.totalNet()), "Tahun berjalan", null, true, slipSpark)
        );
        stats.addClassName("pr-grid-4");
        stats.setWidthFull();
        add(stats);

        if (slips.isEmpty()) {
            add(new EmptyState(
                    "Belum ada slip gaji",
                    "Slip gajimu akan muncul di sini setelah payroll dibayarkan.",
                    null
            ));
        } else {
            PageCard historyCard = new PageCard(new H2("Riwayat Slip 12 Bulan Terakhir"));
            Div timeline = new Div();
            timeline.addClassName("pr-timeline");
            for (PayslipUseCase.PayslipEntry entry : slips.stream().limit(12).toList()) {
                Div item = new Div();
                item.addClassName("pr-timeline-item");
                Span title = new Span(presenter.periodLabel(entry.run().getPeriodYear(), entry.run().getPeriodMonth())
                        + " · " + presenter.rupiah(entry.item().getNetPay()));
                title.getStyle().set("font-weight", "600");
                Span meta = new Span("Dibayar " + presenter.dateTime(entry.run().getPaidAt()));
                meta.addClassName("pr-small");
                item.add(title, meta);
                timeline.add(item);
            }
            historyCard.add(timeline);
            add(historyCard);
        }
    }

    private void buildAdminDashboard() {
        Button usersBtn = new Button("Kelola Pengguna", e -> getUI().ifPresent(ui -> ui.navigate("users")));
        usersBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button rulesBtn = new Button("Aturan Regulasi", e -> getUI().ifPresent(ui -> ui.navigate("rules")));
        Button auditBtn = new Button("Audit Log", e -> getUI().ifPresent(ui -> ui.navigate("audit")));

        Div cards = new Div(
                new KpiCard("Akun & Peran", "Pengguna", "Kelola akun dan reset kata sandi", null, true, List.of()),
                new KpiCard("Regulasi Payroll", "Aturan & TER", "Kelola versi tarif pajak dan BPJS", null, true, List.of()),
                new KpiCard("Kepatuhan", "Audit Log", "Pantau aktivitas sistem append-only", null, true, List.of())
        );
        cards.addClassName("pr-grid-cards");
        cards.setWidthFull();
        add(cards, new PageCard(new H2("Pintasan Administrasi"), usersBtn, rulesBtn, auditBtn));
    }

    private PageCard buildRunTimelineCard(List<PayrollRun> runs) {
        PageCard card = new PageCard(new H2("Linimasa Periode Payroll"));
        Div timeline = new Div();
        timeline.addClassName("pr-timeline");
        for (PayrollRun r : runs.stream().limit(6).toList()) {
            Div item = new Div();
            item.addClassName("pr-timeline-item");
            Span title = new Span(presenter.periodLabel(r.getPeriodYear(), r.getPeriodMonth())
                    + " · " + presenter.statusLabel(r.getStatus()));
            title.getStyle().set("font-weight", "600");
            Span detail = new Span("Neto: " + presenter.rupiah(r.getTotalNet())
                    + " | Diperbarui: " + presenter.dateTime(r.getCreatedAt()));
            detail.addClassName("pr-small");
            item.add(title, detail);
            timeline.add(item);
        }
        card.add(timeline);
        return card;
    }

    private MiniBarChart buildNetTrendChart(String title, List<PayrollRun> runs) {
        List<PayrollRun> recent = new ArrayList<>(runs.stream().limit(6).toList());
        Collections.reverse(recent);
        List<MiniBarChart.BarPoint> points = recent.stream()
                .map(r -> {
                    long amount = r.getTotalEmployerCost() > 0 ? r.getTotalEmployerCost() : r.getTotalNet();
                    return new MiniBarChart.BarPoint(
                            presenter.periodLabel(r.getPeriodYear(), r.getPeriodMonth()),
                            amount,
                            presenter.compactRupiah(amount)
                    );
                })
                .toList();
        return new MiniBarChart(title, points);
    }

    private static List<Long> sparkSeries(List<PayrollRun> runs, boolean employerCost) {
        List<PayrollRun> recent = new ArrayList<>(runs.stream().limit(6).toList());
        Collections.reverse(recent);
        return recent.stream()
                .map(r -> employerCost && r.getTotalEmployerCost() > 0 ? r.getTotalEmployerCost() : r.getTotalNet())
                .toList();
    }

    private record DeltaInfo(String text, boolean positive) {
    }

    private static DeltaInfo computeDelta(long current, long previous) {
        if (previous <= 0L || current <= 0L) {
            return new DeltaInfo("", true);
        }
        long pct = ((current - previous) * 100L) / previous;
        String sign = pct > 0 ? "+" : "";
        return new DeltaInfo(sign + pct + "% vs lalu", pct >= 0);
    }
}
