package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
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
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MiniBarChart;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.RunStepper;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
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
 * Beranda aplikasi yang menyesuaikan informasi utama berdasarkan peran pengguna.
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
                "Peran aktif: " + presenter.roleLabel(user.getRole())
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
        List<PayrollRun> runs = payrollUseCase.listRuns(hr);
        PayrollRun latestRun = runs.isEmpty() ? null : runs.getFirst();

        Div stats = new Div(
                new StatCard("Karyawan Aktif", String.valueOf(activeEmployees), "Terdaftar aktif periode ini"),
                new StatCard("Kesiapan Periode " + presenter.periodLabel(currentYm.getYear(), currentYm.getMonthValue()),
                        errors + " blokir", warns + " peringatan"),
                new StatCard("Run Terakhir",
                        latestRun == null ? "Belum ada" : presenter.periodLabel(latestRun.getPeriodYear(), latestRun.getPeriodMonth()),
                        latestRun == null ? "Buat run baru di menu Run Payroll" : presenter.statusLabel(latestRun.getStatus()))
        );
        stats.addClassName("pr-grid-cards");
        add(stats);

        if (latestRun != null) {
            Button detailBtn = new Button("Buka Detail Run",
                    e -> getUI().ifPresent(ui -> ui.navigate("payroll/" + latestRun.getId())));
            detailBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            add(new PageCard(
                    new H2("Progres Run " + presenter.periodLabel(latestRun.getPeriodYear(), latestRun.getPeriodMonth())),
                    new RunStepper(latestRun.getStatus()),
                    detailBtn
            ));
            add(new PageCard(buildNetTrendChart("Tren Total Neto Payroll", runs)));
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

        Div stats = new Div(
                new StatCard("Menunggu Persetujuan", String.valueOf(waitingApproval), "Run berstatus Terhitung"),
                new StatCard("Siap Dibayarkan", String.valueOf(readyToPay), "Run berstatus Disetujui"),
                new StatCard("Total Neto Terakhir",
                        latest == null ? "-" : presenter.compactRupiah(latest.getTotalNet()),
                        latest == null ? "Belum ada run" : presenter.periodLabel(latest.getPeriodYear(), latest.getPeriodMonth())),
                new StatCard("PPh 21 & Biaya Perusahaan",
                        latest == null ? "-" : presenter.compactRupiah(latest.getTotalPph21()),
                        latest == null ? "-" : "Biaya: " + presenter.compactRupiah(latest.getTotalEmployerCost()))
        );
        stats.addClassName("pr-grid-cards");
        add(stats);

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
        if (!runs.isEmpty()) {
            add(new PageCard(buildNetTrendChart("Tren Total Biaya Perusahaan", runs)));
        }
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

    private void buildEmployeeDashboard(User employee) {
        int currentYear = LocalDate.now(clock).getYear();
        YtdSummary ytd = payslipUseCase.ytdSummary(employee, currentYear);
        List<PayslipUseCase.PayslipEntry> slips = payslipUseCase.mySlips(employee);

        Div stats = new Div(
                new StatCard("Bruto Tahun " + currentYear, presenter.rupiah(ytd.totalGross()), ytd.paidMonths() + " bulan dibayar"),
                new StatCard("PPh 21 Tahun " + currentYear, presenter.rupiah(ytd.totalPph21()), "Akumulasi pemotongan"),
                new StatCard("Iuran BPJS Karyawan", presenter.rupiah(ytd.totalBpjsEmp()), "Kesehatan, JHT, JP"),
                new StatCard("Total Diterima (Neto)", presenter.rupiah(ytd.totalNet()), "Tahun berjalan")
        );
        stats.addClassName("pr-grid-cards");
        add(stats);

        if (slips.isEmpty()) {
            add(new EmptyState(
                    "Belum ada slip gaji",
                    "Slip gajimu akan muncul di sini setelah payroll dibayarkan.",
                    null
            ));
        } else {
            PayslipUseCase.PayslipEntry latest = slips.getFirst();
            Button openBtn = new Button("Lihat Semua Slip Saya",
                    e -> getUI().ifPresent(ui -> ui.navigate("my-payslips")));
            openBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            add(new PageCard(
                    new H2("Slip Terbaru: " + presenter.periodLabel(latest.run().getPeriodYear(), latest.run().getPeriodMonth())),
                    new Paragraph("Gaji bersih: " + presenter.rupiah(latest.item().getNetPay())
                            + " | Tanggal bayar: " + presenter.dateTime(latest.run().getPaidAt())),
                    openBtn
            ));
        }
    }

    private void buildAdminDashboard() {
        Button usersBtn = new Button("Kelola Pengguna", e -> getUI().ifPresent(ui -> ui.navigate("users")));
        usersBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button rulesBtn = new Button("Aturan Regulasi", e -> getUI().ifPresent(ui -> ui.navigate("rules")));
        Button auditBtn = new Button("Audit Log", e -> getUI().ifPresent(ui -> ui.navigate("audit")));

        Div cards = new Div(
                new StatCard("Akun & Peran", "Kelola Pengguna", "Buat akun dan reset kata sandi"),
                new StatCard("Regulasi Payroll", "Aturan & Tabel TER", "Kelola versi tarif pajak dan BPJS"),
                new StatCard("Kepatuhan", "Audit Log", "Pantau aktivitas sistem")
        );
        cards.addClassName("pr-grid-cards");
        add(cards, new PageCard(new H2("Pintasan Administrasi"), usersBtn, rulesBtn, auditBtn));
    }
}
