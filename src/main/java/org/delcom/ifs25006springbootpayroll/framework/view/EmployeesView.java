package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.Avatar;
import org.delcom.ifs25006springbootpayroll.framework.view.component.EmptyState;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.SampleDataUseCase;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Daftar karyawan berpaginasi di sisi server dengan avatar inisial, chip filter cepat, pencarian, dan kartu responsif.
 */
@Route(value = "employees", layout = MainLayout.class)
@PageTitle("Karyawan - Sistem Penggajian")
public class EmployeesView extends VerticalLayout implements BeforeEnterObserver {

    private final EmployeeUseCase employeeUseCase;
    private final DepartmentUseCase departmentUseCase;
    private final SampleDataUseCase sampleDataUseCase;
    private final PayrollPresenter presenter;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private User actor;

    private final TextField searchField = new TextField("Cari Nama atau Nomor");
    private final ComboBox<Department> deptFilter = new ComboBox<>("Departemen");
    private final ComboBox<EmployeeStatus> statusFilter = new ComboBox<>("Status", EmployeeStatus.values());
    private final Grid<Employee> grid = new Grid<>(Employee.class, false);
    private final Div mobileCards = new Div();
    private final EmptyState emptyState;
    private final PageCard tableCard;
    private Map<Integer, String> deptNames = Map.of();
    private boolean compactDensity = false;

    public EmployeesView(
            EmployeeUseCase employeeUseCase,
            DepartmentUseCase departmentUseCase,
            SampleDataUseCase sampleDataUseCase,
            PayrollPresenter presenter,
            IUserRepository userRepository,
            TokenSigner tokenSigner
    ) {
        this.employeeUseCase = employeeUseCase;
        this.departmentUseCase = departmentUseCase;
        this.sampleDataUseCase = sampleDataUseCase;
        this.presenter = presenter;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        Button aiSeedBtn = new Button("Data Contoh (AI)", e -> openSampleDataDialog());
        aiSeedBtn.setId("employee-ai-seed");
        aiSeedBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);

        Button addBtn = new Button("Tambah Karyawan", e -> getUI().ifPresent(ui -> ui.navigate("employees/new")));
        addBtn.setId("employee-add");
        addBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        add(new PageHeader("Karyawan", "Kelola data induk kepegawaian, PTKP, BPJS, dan rekening bank.", aiSeedBtn, addBtn));

        searchField.setId("employee-search");
        searchField.setPlaceholder("Nama atau EMP-...");
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.addValueChangeListener(e -> reloadGrid());
        UiHelpers.setInnerInputId(searchField, "employee-search-input");

        deptFilter.setItemLabelGenerator(Department::getName);
        deptFilter.setClearButtonVisible(true);
        deptFilter.addValueChangeListener(e -> reloadGrid());

        statusFilter.setItemLabelGenerator(s -> s == EmployeeStatus.ACTIVE ? "Aktif" : "Nonaktif");
        statusFilter.setClearButtonVisible(true);
        statusFilter.addValueChangeListener(e -> reloadGrid());

        Button densityBtn = new Button("Tampilan Ringkas");
        densityBtn.setId("employee-density-toggle");
        densityBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        HorizontalLayout filterBar = new HorizontalLayout(searchField, deptFilter, statusFilter, densityBtn);
        filterBar.setWidthFull();
        filterBar.setAlignItems(Alignment.END);
        filterBar.getStyle().set("flex-wrap", "wrap");

        Button chipAll = chipButton("Semua", null);
        Button chipActive = chipButton("Hanya Aktif", EmployeeStatus.ACTIVE);
        Button chipInactive = chipButton("Nonaktif", EmployeeStatus.INACTIVE);
        Div chips = new Div(chipAll, chipActive, chipInactive);
        chips.addClassName("pr-filter-chips");
        chips.setWidthFull();
        mobileCards.setWidthFull();

        grid.addClassName("pr-desktop-only-grid");
        grid.addColumn(Employee::getEmployeeNo).setHeader("Nomor").setAutoWidth(true);
        grid.addComponentColumn(e -> {
            Span name = new Span(e.getFullName());
            name.getStyle().set("font-weight", "600");
            HorizontalLayout row = new HorizontalLayout(new Avatar(e.getFullName()), name);
            row.setAlignItems(Alignment.CENTER);
            row.setSpacing(true);
            return row;
        }).setHeader("Nama").setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(e -> deptNames.getOrDefault(e.getDepartmentId(), "-")).setHeader("Departemen").setAutoWidth(true);
        grid.addColumn(Employee::getPositionTitle).setHeader("Jabatan").setAutoWidth(true);
        grid.addComponentColumn(e -> StatusBadge.forEmployee(e.getStatus())).setHeader("Status").setAutoWidth(true);
        grid.addComponentColumn(e -> {
            Button open = new Button("Detail", ev -> getUI().ifPresent(ui -> ui.navigate("employees/" + e.getId())));
            open.addThemeVariants(ButtonVariant.LUMO_SMALL);
            return open;
        }).setHeader("Aksi").setAutoWidth(true);
        grid.setPageSize(25);

        mobileCards.addClassName("pr-mobile-cards");

        Button emptyCta = new Button("Tambah Karyawan Pertama", e -> getUI().ifPresent(ui -> ui.navigate("employees/new")));
        emptyCta.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        emptyState = new EmptyState(
                "Belum ada karyawan",
                "Belum ada karyawan. Tambahkan karyawan pertama untuk memulai.",
                emptyCta
        );
        emptyState.setVisible(false);

        tableCard = new PageCard(filterBar, chips, grid, mobileCards, emptyState);
        densityBtn.addClickListener(e -> {
            compactDensity = !compactDensity;
            if (compactDensity) {
                tableCard.addClassName("pr-density-compact");
                densityBtn.setText("Tampilan Nyaman");
            } else {
                tableCard.removeClassName("pr-density-compact");
                densityBtn.setText("Tampilan Ringkas");
            }
        });
        add(tableCard);
    }

    private Button chipButton(String label, EmployeeStatus target) {
        Button b = new Button(label, e -> statusFilter.setValue(target));
        b.addClassName("pr-chip");
        b.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        return b;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null || !actor.getRole().can(Permission.VIEW_EMPLOYEES)) {
            return;
        }
        reloadDepartmentsAndGrid();
    }

    private void reloadDepartmentsAndGrid() {
        var depts = departmentUseCase.listAll();
        deptNames = depts.stream().collect(Collectors.toMap(Department::getId, Department::getName));
        deptFilter.setItems(depts);

        grid.setDataProvider(DataProvider.fromCallbacks(
                q -> employeeUseCase.search(actor, currentFilter(), q.getOffset(), q.getLimit()).stream(),
                q -> (int) employeeUseCase.count(actor, currentFilter())
        ));
        updateEmptyVisibility(actor);
    }

    private void openSampleDataDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Buat Data Contoh Karyawan (AI)");
        d.setWidth("min(840px, 95vw)");

        IntegerField countField = new IntegerField("Jumlah Karyawan");
        countField.setValue(5);
        countField.setMin(1);
        countField.setMax(15);
        countField.setStepButtonsVisible(true);

        TextField hintField = new TextField("Konteks Perusahaan (opsional)");
        hintField.setPlaceholder("Contoh: startup teknologi, tim produk & keuangan");
        hintField.setWidthFull();

        Checkbox fillAttBox = new Checkbox("Sekaligus isi absensi hadir penuh bulan berjalan", true);

        Grid<SampleDataUseCase.SampleEmployeeDraft> previewGrid = new Grid<>(SampleDataUseCase.SampleEmployeeDraft.class, false);
        previewGrid.addColumn(SampleDataUseCase.SampleEmployeeDraft::fullName).setHeader("Nama").setAutoWidth(true).setFlexGrow(1);
        previewGrid.addColumn(SampleDataUseCase.SampleEmployeeDraft::department).setHeader("Departemen").setAutoWidth(true);
        previewGrid.addColumn(SampleDataUseCase.SampleEmployeeDraft::positionTitle).setHeader("Jabatan").setAutoWidth(true);
        previewGrid.addColumn(r -> r.ptkpStatus().label()).setHeader("PTKP").setAutoWidth(true);
        previewGrid.addColumn(r -> presenter.rupiah(r.basicSalary())).setHeader("Gaji Pokok").setAutoWidth(true);
        previewGrid.addColumn(SampleDataUseCase.SampleEmployeeDraft::bankName).setHeader("Bank").setAutoWidth(true);
        previewGrid.setAllRowsVisible(true);
        previewGrid.setVisible(false);

        List<SampleDataUseCase.SampleEmployeeDraft> holder = new ArrayList<>();
        Button saveBtn = new Button("Simpan Data Contoh");
        saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveBtn.setEnabled(false);

        Button generateBtn = new Button("Generate Pratinjau (AI)", e -> {
            try {
                int count = countField.getValue() == null ? 5 : countField.getValue();
                List<SampleDataUseCase.SampleEmployeeDraft> preview = sampleDataUseCase.generatePreview(actor, count, hintField.getValue());
                holder.clear();
                holder.addAll(preview);
                previewGrid.setItems(preview);
                previewGrid.setVisible(!preview.isEmpty());
                saveBtn.setEnabled(!preview.isEmpty());
                UiHelpers.notifySuccess("Berhasil membuat " + preview.size() + " pratinjau karyawan.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        generateBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);

        saveBtn.addClickListener(e -> {
            try {
                int saved = sampleDataUseCase.saveSamples(actor, holder, Boolean.TRUE.equals(fillAttBox.getValue()));
                d.close();
                reloadDepartmentsAndGrid();
                UiHelpers.notifySuccess("Berhasil menambahkan " + saved + " karyawan contoh.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });

        HorizontalLayout form = new HorizontalLayout(countField, hintField);
        form.setWidthFull();
        form.setFlexGrow(1, hintField);
        form.getStyle().set("flex-wrap", "wrap");

        d.add(new VerticalLayout(form, fillAttBox, generateBtn, previewGrid));
        d.getFooter().add(new Button("Batal", e -> d.close()), saveBtn);
        d.open();
    }

    private void reloadGrid() {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        grid.getDataProvider().refreshAll();
        updateEmptyVisibility(actor);
    }

    private void updateEmptyVisibility(User actor) {
        long count = employeeUseCase.count(actor, currentFilter());
        boolean isEmpty = count == 0 && (searchField.getValue() == null || searchField.getValue().isBlank())
                && deptFilter.getValue() == null && statusFilter.getValue() == null;
        emptyState.setVisible(isEmpty);
        grid.setVisible(!isEmpty);
        mobileCards.setVisible(!isEmpty);
        mobileCards.removeAll();
        if (!isEmpty) {
            List<Employee> preview = employeeUseCase.search(actor, currentFilter(), 0, 25);
            for (Employee emp : preview) {
                Div card = new Div();
                card.addClassName("pr-mobile-card");
                Span title = new Span(emp.getEmployeeNo() + " · " + emp.getFullName());
                title.getStyle().set("font-weight", "600");
                HorizontalLayout head = new HorizontalLayout(new Avatar(emp.getFullName()), title);
                head.setAlignItems(Alignment.CENTER);
                head.setSpacing(true);
                Span sub = new Span(deptNames.getOrDefault(emp.getDepartmentId(), "-") + " | " + emp.getPositionTitle());
                sub.addClassName("pr-small");
                Button detail = new Button("Detail", ev -> getUI().ifPresent(ui -> ui.navigate("employees/" + emp.getId())));
                detail.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
                HorizontalLayout row = new HorizontalLayout(StatusBadge.forEmployee(emp.getStatus()), detail);
                row.setWidthFull();
                row.setJustifyContentMode(JustifyContentMode.BETWEEN);
                row.setAlignItems(Alignment.CENTER);
                card.add(head, sub, row);
                mobileCards.add(card);
            }
        }
    }

    private EmployeeFilter currentFilter() {
        Department d = deptFilter.getValue();
        return new EmployeeFilter(searchField.getValue(), d == null ? null : d.getId(), statusFilter.getValue());
    }
}
