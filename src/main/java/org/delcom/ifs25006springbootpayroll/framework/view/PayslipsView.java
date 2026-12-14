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
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipDiffUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipUseCase;

import java.time.Clock;
import java.time.LocalDate;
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

        add(new PageHeader("Slip Gaji Saya", "Slip gaji bulanan yang sudah berstatus Dibayar."));
        add(statsWrap, listWrap);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        statsWrap.removeAll();
        listWrap.removeAll();

        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        int year = LocalDate.now(clock).getYear();
        YtdSummary ytd = payslipUseCase.ytdSummary(actor, year);

        Div cards = new Div(
                new StatCard("Bruto " + year, presenter.rupiah(ytd.totalGross()), ytd.paidMonths() + " bulan"),
                new StatCard("PPh 21 " + year, presenter.rupiah(ytd.totalPph21()), "Total pemotongan"),
                new StatCard("BPJS Karyawan", presenter.rupiah(ytd.totalBpjsEmp()), "Kesehatan, JHT, JP"),
                new StatCard("Total Neto", presenter.rupiah(ytd.totalNet()), "Diterima")
        );
        cards.addClassName("pr-grid-cards");
        statsWrap.add(cards);

        List<PayslipUseCase.PayslipEntry> slips = payslipUseCase.mySlips(actor);
        if (slips.isEmpty()) {
            listWrap.add(new EmptyState(
                    "Belum ada slip gaji",
                    "Slip gajimu akan muncul di sini setelah payroll dibayarkan.",
                    null
            ));
            return;
        }

        listWrap.addClassName("pr-grid-cards");
        for (PayslipUseCase.PayslipEntry entry : slips) {
            Button openBtn = new Button("Buka & Cetak Slip",
                    e -> new PayslipDialog(
                            appSettings.companyName(),
                            entry.run(),
                            entry.item(),
                            presenter,
                            aiAssistantUseCase,
                            payslipDiffUseCase,
                            actor
                    ).open());
            openBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            PageCard card = new PageCard(
                    StatusBadge.forRun(entry.run().getStatus()),
                    new H2(presenter.periodLabel(entry.run().getPeriodYear(), entry.run().getPeriodMonth())),
                    new Paragraph("Gaji bersih: " + presenter.rupiah(entry.item().getNetPay())),
                    new Paragraph("Tanggal bayar: " + presenter.dateTime(entry.run().getPaidAt())),
                    openBtn
            );
            listWrap.add(card);
        }
    }
}
