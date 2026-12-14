package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.AiInsightCard;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuditUseCase;

import java.util.List;
import java.util.Set;

/**
 * Tampilan log audit hanya-baca dengan tampilan tabel atau linimasa serta penanda risiko aktivitas.
 */
@Route(value = "audit", layout = MainLayout.class)
@PageTitle("Audit Log - Sistem Penggajian")
public class AuditLogView extends VerticalLayout implements BeforeEnterObserver {

    private static final Set<AuditAction> HIGH_RISK_ACTIONS = Set.of(
            AuditAction.LOGIN_FAILED,
            AuditAction.LOGIN_LOCKED,
            AuditAction.SENSITIVE_REVEALED,
            AuditAction.RULES_UPDATED,
            AuditAction.RUN_REJECTED
    );

    private final AuditUseCase auditUseCase;
    private final AiAssistantUseCase aiAssistantUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;

    private final DatePicker fromDate = new DatePicker("Dari Tanggal");
    private final DatePicker toDate = new DatePicker("Sampai Tanggal");
    private final TextField actorField = new TextField("Pelaku");
    private final ComboBox<AuditAction> actionBox = new ComboBox<>("Aksi", AuditAction.values());
    private final AiInsightCard aiCard = new AiInsightCard("Ringkasan Aktivitas Audit");
    private final Grid<AuditLog> grid = new Grid<>(AuditLog.class, false);
    private final Div timelineWrap = new Div();
    private final Button viewToggleBtn = new Button("Tampilan Linimasa");
    private boolean timelineMode = false;
    private User actor;

    public AuditLogView(
            AuditUseCase auditUseCase,
            AiAssistantUseCase aiAssistantUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter
    ) {
        this.auditUseCase = auditUseCase;
        this.aiAssistantUseCase = aiAssistantUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        add(new PageHeader("Audit Log", "Catatan aktivitas sensitif dan perubahan data sistem (hanya baca)."));

        actionBox.setItemLabelGenerator(presenter::auditActionLabel);
        actionBox.setClearButtonVisible(true);
        fromDate.setClearButtonVisible(true);
        toDate.setClearButtonVisible(true);
        actorField.setClearButtonVisible(true);

        Button filterBtn = new Button("Terapkan", e -> refreshAuditViews());
        filterBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        viewToggleBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        viewToggleBtn.addClickListener(e -> toggleViewMode());
        Button aiSummaryBtn = new Button("Ringkas Aktivitas (AI)", e -> summarizeCurrentLogs());
        aiSummaryBtn.setId("audit-ai-summarize");
        aiSummaryBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        HorizontalLayout filters = new HorizontalLayout(fromDate, toDate, actorField, actionBox, filterBtn, viewToggleBtn, aiSummaryBtn);
        filters.setAlignItems(Alignment.END);
        filters.setWidthFull();
        filters.getStyle().set("flex-wrap", "wrap");

        grid.addColumn(a -> presenter.dateTime(a.createdAt())).setHeader("Waktu").setAutoWidth(true);
        grid.addColumn(AuditLog::actorName).setHeader("Pelaku").setAutoWidth(true);
        grid.addComponentColumn(a -> {
            Span label = new Span(presenter.auditActionLabel(a.action()));
            if (HIGH_RISK_ACTIONS.contains(a.action())) {
                return new HorizontalLayout(StatusBadge.danger("Sensitif"), label);
            }
            return label;
        }).setHeader("Aksi").setAutoWidth(true);
        grid.addColumn(a -> a.entityType() + (a.entityId() == null ? "" : " #" + a.entityId()))
                .setHeader("Objek").setAutoWidth(true);
        grid.addColumn(AuditLog::detail).setHeader("Detail").setFlexGrow(1);
        grid.setPageSize(25);

        timelineWrap.addClassName("pr-timeline");
        timelineWrap.setWidthFull();
        timelineWrap.setVisible(false);

        add(new PageCard(filters, aiCard, grid, timelineWrap));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null || !actor.getRole().can(Permission.VIEW_AUDIT_LOG)) {
            return;
        }
        aiCard.setVisible(false);
        grid.setDataProvider(DataProvider.fromCallbacks(
                q -> auditUseCase.search(actor, currentFilter(), q.getOffset(), q.getLimit()).stream(),
                q -> (int) auditUseCase.count(actor, currentFilter())
        ));
        renderTimeline();
    }

    private void toggleViewMode() {
        timelineMode = !timelineMode;
        grid.setVisible(!timelineMode);
        timelineWrap.setVisible(timelineMode);
        viewToggleBtn.setText(timelineMode ? "Tampilan Tabel" : "Tampilan Linimasa");
        if (timelineMode) {
            renderTimeline();
        }
    }

    private void refreshAuditViews() {
        grid.getDataProvider().refreshAll();
        if (timelineMode) {
            renderTimeline();
        }
    }

    private void renderTimeline() {
        if (actor == null) {
            return;
        }
        timelineWrap.removeAll();
        List<AuditLog> logs = auditUseCase.search(actor, currentFilter(), 0, 30);
        for (AuditLog log : logs) {
            Div item = new Div();
            item.addClassName("pr-timeline-item");
            HorizontalLayout top = new HorizontalLayout();
            top.setAlignItems(Alignment.CENTER);
            top.setSpacing(true);
            Span title = new Span(presenter.auditActionLabel(log.action()) + " · " + log.actorName());
            title.getStyle().set("font-weight", "600");
            if (HIGH_RISK_ACTIONS.contains(log.action())) {
                top.add(StatusBadge.danger("Risiko"));
            }
            top.add(title);
            Span sub = new Span(presenter.dateTime(log.createdAt()) + " · " + (log.detail() == null ? "-" : log.detail()));
            sub.addClassName("pr-small");
            item.add(top, sub);
            timelineWrap.add(item);
        }
    }

    private void summarizeCurrentLogs() {
        try {
            List<AuditLog> logs = auditUseCase.search(actor, currentFilter(), 0, 50);
            aiCard.showResult("Ringkasan Aktivitas Audit", aiAssistantUseCase.summarizeAuditLogs(actor, logs));
        } catch (DomainException ex) {
            aiCard.showDisabledOrError(ex.getMessage());
        }
    }

    private AuditFilter currentFilter() {
        return new AuditFilter(fromDate.getValue(), toDate.getValue(), actorField.getValue(), actionBox.getValue());
    }
}
