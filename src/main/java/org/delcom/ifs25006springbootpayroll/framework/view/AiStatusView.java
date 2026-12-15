package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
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
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.KpiCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AiAdminUseCase;

import java.util.List;
import java.util.Map;

/**
 * Halaman Pusat Status AI untuk Admin: uji koneksi endpoint, toggle per fitur, kill switch darurat, dan umpan balik.
 */
@Route(value = "ai-status", layout = MainLayout.class)
@PageTitle("Pusat Status AI - Sistem Penggajian")
public class AiStatusView extends VerticalLayout implements BeforeEnterObserver {

    private final AiAdminUseCase aiAdminUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;

    private final Div statsWrap = new Div();
    private final Div healthBanner = new Div();
    private final Checkbox killSwitchBox = new Checkbox("Matikan semua fitur AI sementara (Kill Switch Darurat - biarkan kosong agar AI aktif)");
    private final Div togglesWrap = new Div();
    private final Grid<AiFeedback> feedbackGrid = new Grid<>(AiFeedback.class, false);
    private User admin;

    public AiStatusView(
            AiAdminUseCase aiAdminUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter
    ) {
        this.aiAdminUseCase = aiAdminUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        Button pingBtn = new Button("Uji Koneksi Endpoint", e -> refresh(true));
        pingBtn.setId("ai-ping-btn");
        pingBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        add(new PageHeader("Pusat Status AI", "Kontrol layanan AI, pembatasan fitur, kill switch, dan evaluasi mutu.", pingBtn));

        killSwitchBox.setId("ai-kill-switch");
        killSwitchBox.addValueChangeListener(e -> {
            if (e.isFromClient() && admin != null) {
                aiAdminUseCase.setKillSwitch(admin, Boolean.TRUE.equals(e.getValue()));
                UiHelpers.notifySuccess(Boolean.TRUE.equals(e.getValue()) ? "Kill switch AI diaktifkan." : "Kill switch AI dimatikan.");
                refresh(false);
            }
        });

        statsWrap.setWidthFull();
        healthBanner.setWidthFull();
        togglesWrap.setWidthFull();
        togglesWrap.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("gap", "1rem");

        feedbackGrid.addColumn(f -> presenter.dateTime(f.createdAt())).setHeader("Waktu").setAutoWidth(true);
        feedbackGrid.addColumn(AiFeedback::featureCode).setHeader("Fitur").setAutoWidth(true);
        feedbackGrid.addComponentColumn(f -> f.helpful() ? StatusBadge.info("Membantu") : StatusBadge.danger("Perlu perbaikan"))
                .setHeader("Penilaian").setAutoWidth(true);
        feedbackGrid.addColumn(f -> f.reason() == null ? "-" : f.reason()).setHeader("Catatan").setFlexGrow(1);
        feedbackGrid.setAllRowsVisible(true);

        add(
                statsWrap,
                new PageCard(new H2("Kesehatan & Saklar Darurat"), healthBanner, killSwitchBox),
                new PageCard(new H2("Pengaturan Fitur AI"), togglesWrap),
                new PageCard(new H2("Umpan Balik Pengguna Terbaru"), feedbackGrid)
        );
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        admin = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (admin == null || !admin.getRole().can(Permission.MANAGE_USERS)) {
            return;
        }
        refresh(false);
    }

    private void refresh(boolean probe) {
        AiAdminUseCase.AiAdminSnapshot snap = aiAdminUseCase.getStatus(admin, probe);
        statsWrap.removeAll();
        long totalFb = snap.helpfulCount() + snap.unhelpfulCount();
        String rating = totalFb == 0 ? "-" : ((snap.helpfulCount() * 100L) / totalFb) + "%";
        Div cards = new Div(
                new KpiCard("Total Panggilan AI", String.valueOf(snap.totalCalls()), snap.failedCalls() + " gagal", null, true, List.of()),
                new KpiCard("Latensi Rata-rata", snap.avgLatencyMs() + " ms", "Respons model", null, true, List.of()),
                new KpiCard("Batas Laju", snap.maxPerHour() + "/jam", "Per pengguna", null, true, List.of()),
                new KpiCard("Rating Membantu", rating, totalFb + " total umpan balik", null, true, List.of())
        );
        cards.addClassName("pr-grid-4");
        statsWrap.add(cards);

        healthBanner.removeAll();
        healthBanner.setClassName("pr-banner " + (snap.health().reachable() ? "pr-banner-ok" : "pr-banner-warn"));
        String modelLabel = (snap.health().model() == null || snap.health().model().isBlank())
                ? "(belum diatur)" : snap.health().model();
        healthBanner.add(new Paragraph("Model: " + modelLabel
                + " | Status: " + snap.health().message()
                + " | Streaming: " + (snap.health().streamingSupported() ? "Aktif" : "Fallback non-stream")));

        killSwitchBox.setValue(snap.killSwitch());

        togglesWrap.removeAll();
        for (Map.Entry<String, Boolean> entry : snap.featureToggles().entrySet()) {
            Checkbox box = new Checkbox(entry.getKey().toUpperCase(), Boolean.TRUE.equals(entry.getValue()));
            box.addValueChangeListener(e -> {
                if (e.isFromClient()) {
                    aiAdminUseCase.setFeatureEnabled(admin, entry.getKey(), Boolean.TRUE.equals(e.getValue()));
                    UiHelpers.notifySuccess("Fitur " + entry.getKey() + " diperbarui.");
                }
            });
            togglesWrap.add(box);
        }

        feedbackGrid.setItems(snap.recentFeedback());
    }
}
