package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;

/**
 * Daftar run payroll bulanan beserta dialog pembuatan run baru untuk HR.
 */
@Route(value = "payroll", layout = MainLayout.class)
@PageTitle("Run Payroll - Sistem Penggajian")
public class PayrollRunsView extends VerticalLayout implements BeforeEnterObserver {

    private final PayrollUseCase payrollUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;
    private final Clock clock;

    private final Button createBtn = new Button("Buat Run");
    private final Grid<PayrollRun> grid = new Grid<>(PayrollRun.class, false);
    private final EmptyState emptyState;
    private User actor;

    public PayrollRunsView(
            PayrollUseCase payrollUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.payrollUseCase = payrollUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;
        this.clock = clock;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        createBtn.setId("run-create");
        createBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        createBtn.addClickListener(e -> openCreateDialog());

        add(new PageHeader("Run Payroll", "Pantau status penggajian bulanan dari Draf sampai Dibayar.", createBtn));

        grid.addColumn(r -> presenter.periodLabel(r.getPeriodYear(), r.getPeriodMonth()))
                .setHeader("Periode").setAutoWidth(true);
        grid.addComponentColumn(r -> StatusBadge.forRun(r.getStatus())).setHeader("Status").setAutoWidth(true);
        grid.addColumn(PayrollRun::getWorkingDays).setHeader("Hari Kerja").setAutoWidth(true);
        grid.addColumn(r -> presenter.rupiah(r.getTotalNet())).setHeader("Total Neto").setAutoWidth(true);
        grid.addColumn(r -> presenter.dateTime(r.getCreatedAt())).setHeader("Dibuat").setAutoWidth(true);
        grid.addComponentColumn(r -> {
            Button detail = new Button("Buka Detail", e -> getUI().ifPresent(ui -> ui.navigate("payroll/" + r.getId())));
            detail.addThemeVariants(ButtonVariant.LUMO_SMALL);
            return detail;
        }).setHeader("Aksi").setAutoWidth(true);
        grid.setAllRowsVisible(true);

        emptyState = new EmptyState(
                "Belum ada run payroll",
                "Buat run payroll bulan berjalan untuk memulai pemeriksaan kesiapan dan penghitungan gaji.",
                null
        );
        emptyState.setVisible(false);

        add(new PageCard(grid, emptyState));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null || !actor.getRole().can(Permission.VIEW_PAYROLL_RESULTS)) {
            return;
        }
        createBtn.setVisible(actor.getRole().can(Permission.MANAGE_PAYROLL_RUN));
        refresh();
    }

    private void refresh() {
        List<PayrollRun> runs = payrollUseCase.listRuns(actor);
        grid.setItems(runs);
        grid.setVisible(!runs.isEmpty());
        emptyState.setVisible(runs.isEmpty());
    }

    private void openCreateDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Buat Run Payroll Baru");
        YearMonth now = YearMonth.now(clock);

        Select<Integer> yearSelect = new Select<>();
        yearSelect.setLabel("Tahun");
        yearSelect.setItems(now.getYear() - 1, now.getYear());
        yearSelect.setValue(now.getYear());

        Select<Integer> monthSelect = new Select<>();
        monthSelect.setLabel("Bulan");
        monthSelect.setItems(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        monthSelect.setItemLabelGenerator(m -> presenter.periodLabel(2026, m).replace(" 2026", ""));
        monthSelect.setValue(now.getMonthValue());

        IntegerField workingDaysField = new IntegerField("Jumlah Hari Kerja (Senin sampai Jumat)");
        workingDaysField.setMin(1);
        workingDaysField.setMax(31);
        workingDaysField.setValue(AttendanceUseCase.countWeekdays(now.getYear(), now.getMonthValue()));

        yearSelect.addValueChangeListener(e -> workingDaysField.setValue(
                AttendanceUseCase.countWeekdays(yearSelect.getValue(), monthSelect.getValue())));
        monthSelect.addValueChangeListener(e -> workingDaysField.setValue(
                AttendanceUseCase.countWeekdays(yearSelect.getValue(), monthSelect.getValue())));

        d.add(new VerticalLayout(yearSelect, monthSelect, workingDaysField));

        Button cancel = new Button("Batal", e -> d.close());
        Button save = new Button("Buat Run", e -> {
            try {
                int wd = workingDaysField.getValue() == null ? 22 : workingDaysField.getValue();
                PayrollRun created = payrollUseCase.createRun(actor, yearSelect.getValue(), monthSelect.getValue(), wd);
                d.close();
                UiHelpers.notifySuccess("Run periode " + presenter.periodLabel(created.getPeriodYear(), created.getPeriodMonth()) + " dibuat.");
                getUI().ifPresent(ui -> ui.navigate("payroll/" + created.getId()));
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(cancel, save);
        d.open();
    }
}
