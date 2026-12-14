package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.KpiCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipDiffUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Daftar slip gaji pribadi karyawan yang sudah dibayarkan beserta ringkasan tahun berjalan.
 */
@Route(value = "my-payslips", layout = MainLayout.class)
@PageTitle("Slip Gaji Saya - Sistem Penggajian")
public class PayslipsView extends VerticalLayout implements BeforeEnterObserver {

    private final PayslipUseCase payslipUseCase;
    private final AiAssistantUseCase aiAssistantUseCase;
    private final PayslipDiffUseCase payslipDiffUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final AppConfig.AppSettings appSettings;
    private final PayrollPresenter presenter;
    private final Clock clock;

    private final Div headerWrap = new Div();
    private final Div heroWrap = new Div();
    private final Div statsWrap = new Div();
    private final Div listWrap = new Div();

    public PayslipsView(
            PayslipUseCase payslipUseCase,
            AiAssistantUseCase aiAssistantUseCase,
            PayslipDiffUseCase payslipDiffUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            AppConfig.AppSettings appSettings,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.payslipUseCase = payslipUseCase;
        this.aiAssistantUseCase = aiAssistantUseCase;
        this.payslipDiffUseCase = payslipDiffUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.appSettings = appSettings;
        this.presenter = presenter;
        this.clock = clock;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        headerWrap.setWidthFull();
        heroWrap.setWidthFull();
        statsWrap.setWidthFull();
        listWrap.setWidthFull();

        add(headerWrap, heroWrap, statsWrap, listWrap);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        headerWrap.removeAll();
        heroWrap.removeAll();
        statsWrap.removeAll();
        listWrap.removeAll();

        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        int year = LocalDate.now(clock).getYear();
        YtdSummary ytd = payslipUseCase.ytdSummary(actor, year);
        List<PayslipUseCase.PayslipEntry> slips = payslipUseCase.mySlips(actor);

        if (slips.isEmpty()) {
            Button profileNav = new Button("Lihat Profil", e -> getUI().ifPresent(ui -> ui.navigate("profile")));
            profileNav.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            headerWrap.add(new PageHeader(
                    "Slip Gaji Saya",
                    "Ringkasan penghasilan tahun berjalan dan arsip slip gaji bulanan.",
                    profileNav
            ));
        } else {
            PayslipUseCase.PayslipEntry latest = slips.getFirst();
            Button latestHeaderBtn = new Button("Buka Slip Terbaru", e -> openSlipDialog(actor, latest));
            latestHeaderBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            headerWrap.add(new PageHeader(
                    "Slip Gaji Saya",
                    "Ringkasan penghasilan tahun berjalan dan arsip slip gaji bulanan.",
                    latestHeaderBtn
            ));
        }

        heroWrap.add(buildWalletBanner(actor, year, slips));

        List<Long> spark = new ArrayList<>(slips.stream().limit(12).map(s -> s.item().getNetPay()).toList());
        Collections.reverse(spark);

        Div cards = new Div(
                new KpiCard("Bruto " + year, presenter.rupiah(ytd.totalGross()), ytd.paidMonths() + " bulan dibayar", null, true, List.of()),
                new KpiCard("PPh 21 " + year, presenter.rupiah(ytd.totalPph21()), "Total pemotongan pajak", null, true, List.of()),
                new KpiCard("BPJS Karyawan", presenter.rupiah(ytd.totalBpjsEmp()), "Kesehatan, JHT, dan JP", null, true, List.of()),
                new KpiCard("Total Neto " + year, presenter.rupiah(ytd.totalNet()), "Akumulasi diterima", null, true, spark)
        );
        cards.addClassName("pr-grid-4");
        statsWrap.add(cards);

        if (slips.isEmpty()) {
            Button profileBtn = new Button("Periksa Data Profil", e -> getUI().ifPresent(ui -> ui.navigate("profile")));
            profileBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            listWrap.add(new EmptyState(
                    "Belum ada slip gaji",
                    "Slip gaji bulananmu akan muncul otomatis di sini setelah HR dan Finance menyelesaikan pembayaran payroll.",
                    profileBtn
            ));
            return;
        }

        H2 sectionTitle = new H2("Arsip Slip Bulanan (" + slips.size() + ")");
        sectionTitle.getStyle().set("margin", "0.25rem 0 0.75rem 0");

        Div archiveGrid = new Div();
        archiveGrid.addClassName("pr-payslip-list");
        for (PayslipUseCase.PayslipEntry entry : slips) {
            archiveGrid.add(buildSlipCard(actor, entry));
        }
        listWrap.add(sectionTitle, archiveGrid);
    }

    private Div buildWalletBanner(User actor, int year, List<PayslipUseCase.PayslipEntry> slips) {
        Div wallet = new Div();
        wallet.addClassName("pr-wallet-card");

        Div meta = new Div();
        meta.addClassName("pr-wallet-meta");

        Div actions = new Div();
        actions.addClassName("pr-wallet-actions");

        if (slips.isEmpty()) {
            H2 heading = new H2("Ringkasan Penghasilan " + year);
            Span amount = new Span("Rp 0");
            amount.addClassName("pr-wallet-amount");
            Paragraph sub = new Paragraph(
                    "Belum ada periode payroll berstatus Dibayar untuk akun ini di tahun " + year + "."
            );
            sub.addClassName("pr-wallet-sub");
            meta.add(heading, amount, sub);

            Button profileBtn = new Button("Periksa Data Profil", e -> getUI().ifPresent(ui -> ui.navigate("profile")));
            styleLightBannerButton(profileBtn);
            actions.add(profileBtn);
        } else {
            PayslipUseCase.PayslipEntry latest = slips.getFirst();
            H2 heading = new H2("Gaji Bersih Terakhir · "
                    + presenter.periodLabel(latest.run().getPeriodYear(), latest.run().getPeriodMonth()));
            Span amount = new Span(presenter.rupiah(latest.item().getNetPay()));
            amount.addClassName("pr-wallet-amount");
            Paragraph sub = new Paragraph(
                    "Dibayar pada " + presenter.dateTime(latest.run().getPaidAt())
                            + " · Bruto " + presenter.rupiah(latest.item().getGrossIncome())
                            + " · PPh 21 " + presenter.rupiah(latest.item().getPph21())
            );
            sub.addClassName("pr-wallet-sub");
            meta.add(heading, amount, sub);

            Button openLatestBtn = new Button("Buka Slip Terbaru", e -> openSlipDialog(actor, latest));
            styleLightBannerButton(openLatestBtn);
            actions.add(openLatestBtn);
        }

        wallet.add(meta, actions);
        return wallet;
    }

    private Div buildSlipCard(User actor, PayslipUseCase.PayslipEntry entry) {
        Div card = new Div();
        card.addClassName("pr-payslip-card");

        Div head = new Div();
        head.addClassName("pr-payslip-card-head");
        H2 periodHeading = new H2(presenter.periodLabel(entry.run().getPeriodYear(), entry.run().getPeriodMonth()));
        head.add(periodHeading, StatusBadge.forRun(entry.run().getStatus()));

        Div netBlock = new Div();
        Span netValue = new Span(presenter.rupiah(entry.item().getNetPay()));
        netValue.addClassName("pr-kpi-val");
        Paragraph netLabel = new Paragraph("Gaji bersih diterima");
        netLabel.addClassName("pr-small");
        netLabel.getStyle().set("margin", "0.15rem 0 0 0");
        netBlock.add(netValue, netLabel);

        Div metrics = new Div(
                metricCell("Bruto", presenter.compactRupiah(entry.item().getGrossIncome())),
                metricCell("PPh 21", presenter.compactRupiah(entry.item().getPph21())),
                metricCell("Potongan", presenter.compactRupiah(entry.item().getTotalDeductions()))
        );
        metrics.addClassName("pr-payslip-metrics");

        Paragraph paidAt = new Paragraph("Dibayar: " + presenter.dateTime(entry.run().getPaidAt()));
        paidAt.addClassName("pr-small");
        paidAt.getStyle().set("margin", "0");

        Button openBtn = new Button("Buka & Cetak Slip", e -> openSlipDialog(actor, entry));
        openBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        openBtn.setWidthFull();

        card.add(head, netBlock, metrics, paidAt, openBtn);
        return card;
    }

    private Div metricCell(String label, String value) {
        Div cell = new Div();
        cell.addClassName("pr-payslip-metric");
        Span lbl = new Span(label);
        lbl.addClassName("pr-payslip-metric-lbl");
        Span val = new Span(value);
        val.addClassName("pr-payslip-metric-val");
        cell.add(lbl, val);
        return cell;
    }

    private void openSlipDialog(User actor, PayslipUseCase.PayslipEntry entry) {
        new PayslipDialog(
                appSettings.companyName(),
                entry.run(),
                entry.item(),
                presenter,
                aiAssistantUseCase,
                payslipDiffUseCase,
                actor
        ).open();
    }

    private static void styleLightBannerButton(Button button) {
        button.getStyle()
                .set("background-color", "#FFFFFF")
                .set("color", "#1E1B4B")
                .set("font-weight", "600");
    }
}
