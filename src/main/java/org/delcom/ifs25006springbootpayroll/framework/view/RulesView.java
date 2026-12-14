package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.AiInsightCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.RuleUseCase;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Penampil aturan pajak, BPJS, lembur berversi serta tabel TER, dengan tambah versi khusus Admin.
 */
@Route(value = "rules", layout = MainLayout.class)
@PageTitle("Aturan Regulasi - Sistem Penggajian")
public class RulesView extends VerticalLayout implements BeforeEnterObserver {

    private final RuleUseCase ruleUseCase;
    private final AiAssistantUseCase aiAssistantUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;
    private final Clock clock;

    private final Button simBtn = new Button("Simulasikan Dampak (AI)");
    private final Button addBtn = new Button("Tambah Versi Aturan");
    private final Grid<RuleEntry> ruleGrid = new Grid<>(RuleEntry.class, false);
    private final Div ruleTimeline = new Div();
    private final Select<String> terCatSelect = new Select<>();
    private final Grid<TerRate> terGrid = new Grid<>(TerRate.class, false);
    private User actor;

    public RulesView(
            RuleUseCase ruleUseCase,
            AiAssistantUseCase aiAssistantUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.ruleUseCase = ruleUseCase;
        this.aiAssistantUseCase = aiAssistantUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;
        this.clock = clock;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        simBtn.setId("rule-ai-simulate");
        simBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        simBtn.addClickListener(e -> openSimulateDialog());

        addBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addBtn.addClickListener(e -> openAddVersionDialog());

        add(new PageHeader("Aturan Regulasi Payroll", "Tarif PTKP, BPJS, lembur, dan tabel TER berversi.", simBtn, addBtn));

        ruleGrid.addColumn(RuleEntry::code).setHeader("Kode Aturan").setAutoWidth(true);
        ruleGrid.addColumn(RuleEntry::value).setHeader("Nilai").setAutoWidth(true);
        ruleGrid.addColumn(r -> presenter.date(r.effectiveFrom())).setHeader("Berlaku Mulai").setAutoWidth(true);
        ruleGrid.addColumn(RuleEntry::sourceNote).setHeader("Dasar Hukum / Sumber").setFlexGrow(1);
        ruleGrid.setAllRowsVisible(true);

        terCatSelect.setLabel("Kategori TER");
        terCatSelect.setItems("A", "B", "C");
        terCatSelect.setValue("A");
        terCatSelect.addValueChangeListener(e -> reloadTer());

        terGrid.addColumn(r -> presenter.rupiah(r.lowerBound())).setHeader("Batas Bawah Bruto").setAutoWidth(true);
        terGrid.addColumn(r -> r.upperBound() == null ? "Di atas batas sebelumnya" : presenter.rupiah(r.upperBound()))
                .setHeader("Batas Atas Bruto").setAutoWidth(true);
        terGrid.addColumn(r -> presenter.percent(r.rate())).setHeader("Tarif Efektif").setAutoWidth(true);
        terGrid.addColumn(r -> presenter.date(r.effectiveFrom())).setHeader("Berlaku Mulai").setAutoWidth(true);
        terGrid.setPageSize(15);

        ruleTimeline.setWidthFull();
        add(
                new PageCard(new H2("Parameter Regulasi"), ruleGrid),
                new PageCard(new H2("Linimasa Versi Aturan"), ruleTimeline),
                new PageCard(new H2("Tabel TER PP 58/2023"), terCatSelect, terGrid)
        );
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null || !actor.getRole().can(Permission.VIEW_RULES)) {
            return;
        }
        addBtn.setVisible(actor.getRole().can(Permission.EDIT_RULES));
        var rules = ruleUseCase.listRules(actor);
        ruleGrid.setItems(rules);
        renderRuleTimeline(rules);
        reloadTer();
    }

    private void renderRuleTimeline(java.util.List<RuleEntry> rules) {
        ruleTimeline.removeAll();
        ruleTimeline.addClassName("pr-timeline");
        rules.stream()
                .sorted(java.util.Comparator.comparing(RuleEntry::effectiveFrom).reversed())
                .limit(10)
                .forEach(r -> {
                    Div item = new Div();
                    item.addClassName("pr-timeline-item");
                    Span title = new Span(r.code() + " = " + r.value());
                    title.getStyle().set("font-weight", "600");
                    Span meta = new Span("Berlaku mulai " + presenter.date(r.effectiveFrom()) + " · " + r.sourceNote());
                    meta.addClassName("pr-small");
                    item.add(title, meta);
                    ruleTimeline.add(item);
                });
    }

    private void reloadTer() {
        if (actor == null || terCatSelect.getValue() == null) {
            return;
        }
        terGrid.setItems(ruleUseCase.listTerRates(actor, terCatSelect.getValue(), LocalDate.now(clock)));
    }

    private void openAddVersionDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Tambah Versi Aturan Baru");
        Div warn = new Div();
        warn.setWidthFull();
        warn.addClassName("pr-banner");
        warn.addClassName("pr-banner-warn");
        warn.setText("Versi baru berlaku mulai tanggal efektif ke depan dan tidak mengubah slip yang sudah Disetujui atau Dibayar.");

        TextField code = new TextField("Kode Aturan (misal MINIMUM_WAGE)");
        TextField val = new TextField("Nilai Baru");
        DatePicker eff = new DatePicker("Tanggal Berlaku Mulai");
        eff.setValue(LocalDate.now(clock).plusDays(1));
        TextField note = new TextField("Catatan Dasar Hukum / SK");

        d.add(new VerticalLayout(warn, code, val, eff, note));

        Button cancel = new Button("Batal", e -> d.close());
        Button save = new Button("Simpan Versi", e -> {
            try {
                ruleUseCase.addVersion(actor, code.getValue(), val.getValue(), eff.getValue(), note.getValue());
                d.close();
                var updated = ruleUseCase.listRules(actor);
                ruleGrid.setItems(updated);
                renderRuleTimeline(updated);
                UiHelpers.notifySuccess("Versi aturan baru ditambahkan.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(cancel, save);
        d.open();
    }

    private void openSimulateDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Simulasi Dampak Perubahan Aturan (AI)");
        d.setWidth("min(680px, 95vw)");

        TextField code = new TextField("Kode Aturan (misal MINIMUM_WAGE atau BPJS_KES_CAP)");
        code.setWidthFull();
        TextField oldVal = new TextField("Nilai Saat Ini");
        oldVal.setWidthFull();
        TextField newVal = new TextField("Usulan Nilai Baru");
        newVal.setWidthFull();

        AiInsightCard insightCard = new AiInsightCard("Estimasi Dampak Aturan");
        Button analyzeBtn = new Button("Analisis Dampak (AI)", e -> {
            try {
                String res = aiAssistantUseCase.explainRuleImpact(actor, code.getValue(), oldVal.getValue(), newVal.getValue());
                insightCard.showResult("Estimasi Dampak " + code.getValue().trim(), res);
            } catch (DomainException ex) {
                insightCard.showDisabledOrError(ex.getMessage());
            }
        });
        analyzeBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        d.add(new VerticalLayout(code, oldVal, newVal, insightCard));
        d.getFooter().add(new Button("Tutup", e -> d.close()), analyzeBtn);
        d.open();
    }
}
