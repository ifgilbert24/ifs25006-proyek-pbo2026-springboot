package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ConfirmActionDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MoneyField;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.SensitiveText;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Formulir tambah dan ubah karyawan lengkap dengan gaji effective-dated, tunjangan, PTKP/BPJS, dan penyamaran data sensitif.
 */
@Route(value = "employees/:id", layout = MainLayout.class)
@PageTitle("Detail Karyawan - Sistem Penggajian")
public class EmployeeFormView extends VerticalLayout implements BeforeEnterObserver, BeforeLeaveObserver {

    private final EmployeeUseCase employeeUseCase;
    private final DepartmentUseCase departmentUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;
    private final Clock clock;

    private final TextField fullNameField = new TextField("Nama Lengkap");
    private final TextField nikField = new TextField("NIK (16 digit)");
    private final TextField bankNameField = new TextField("Nama Bank");
    private final TextField bankAccountNoField = new TextField("Nomor Rekening");
    private final TextField bankHolderField = new TextField("Nama Pemilik Rekening");

    private final ComboBox<Department> deptBox = new ComboBox<>("Departemen");
    private final TextField positionField = new TextField("Jabatan");
    private final ComboBox<EmploymentType> empTypeBox = new ComboBox<>("Tipe Kepegawaian", EmploymentType.values());
    private final DatePicker joinDatePicker = new DatePicker("Tanggal Masuk");
    private final DatePicker endDatePicker = new DatePicker("Tanggal Berakhir / Keluar");

    private final MoneyField initialSalaryField = new MoneyField("Gaji Pokok Awal");
    private final Grid<SalaryRecord> salaryGrid = new Grid<>(SalaryRecord.class, false);
    private final Grid<EmployeeAllowance> allowanceGrid = new Grid<>(EmployeeAllowance.class, false);
    private final List<EmployeeAllowance> editableAllowances = new ArrayList<>();

    private final ComboBox<PtkpStatus> ptkpBox = new ComboBox<>("Status PTKP", PtkpStatus.values());
    private final Checkbox hasNpwpCheck = new Checkbox("Memiliki NPWP");
    private final TextField npwpField = new TextField("Nomor NPWP (15 sampai 16 digit)");
    private final Checkbox bpjsKesCheck = new Checkbox("Ikut BPJS Kesehatan", true);
    private final Checkbox bpjsJhtCheck = new Checkbox("Ikut BPJS JHT", true);
    private final Checkbox bpjsJpCheck = new Checkbox("Ikut BPJS JP", true);
    private final IntegerField jkkClassField = new IntegerField("Kelas Risiko JKK (1 sampai 5)");

    private final IntegerField openMonthsField = new IntegerField("Bulan Sebelumnya Tahun Ini (0 sampai 11)");
    private final MoneyField openGrossField = new MoneyField("Bruto Pajak Sebelumnya");
    private final MoneyField openJhtJpField = new MoneyField("Iuran JHT + JP Karyawan Sebelumnya");
    private final MoneyField openPphField = new MoneyField("PPh 21 Sudah Dipotong Sebelumnya");

    private final Checkbox createAccountCheck = new Checkbox("Buat akun login Karyawan otomatis");
    private final TextField accountUsernameField = new TextField("Username Akun Karyawan");

    private final Div sensitivePanel = new Div();
    private final Div headerWrap = new Div();
    private final Div salaryActions = new Div();
    private final Div allowanceActions = new Div();
    private final Div deactivateActions = new Div();
    private final Div openingBalanceWrap = new Div();
    private final Div accountCreateWrap = new Div();
    private final Paragraph accountLinkedInfo = new Paragraph();

    private final Button saveBtn = new Button("Simpan Data Karyawan");
    private Employee currentEmployee;
    private User actor;
    private boolean dirty;
    private boolean bypassUnsavedGuard;

    public EmployeeFormView(
            EmployeeUseCase employeeUseCase,
            DepartmentUseCase departmentUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.employeeUseCase = employeeUseCase;
        this.departmentUseCase = departmentUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;
        this.clock = clock;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        saveBtn.setId("employee-save");
        saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveBtn.addClickListener(e -> saveEmployee());

        headerWrap.setWidthFull();
        add(headerWrap);

        configureFields();

        Tab t1 = new Tab("Data Pribadi");
        Tab t2 = new Tab("Kepegawaian");
        Tab t3 = new Tab("Gaji & Tunjangan");
        Tab t4 = new Tab("Pajak & BPJS");
        Tab t5 = new Tab("Akun");
        Tabs tabs = new Tabs(t1, t2, t3, t4, t5);
        tabs.setWidthFull();

        Div pane1 = buildPersonalPane();
        Div pane2 = buildEmploymentPane();
        Div pane3 = buildCompensationPane();
        Div pane4 = buildTaxPane();
        Div pane5 = buildAccountPane();

        List<Div> panes = List.of(pane1, pane2, pane3, pane4, pane5);
        panes.forEach(Div::setWidthFull);
        showPane(panes, 0);
        tabs.addSelectedChangeListener(e -> showPane(panes, tabs.getSelectedIndex()));

        add(new PageCard(tabs, pane1, pane2, pane3, pane4, pane5));
    }

    private void configureFields() {
        deptBox.setItemLabelGenerator(Department::getName);
        empTypeBox.setItemLabelGenerator(presenter::employmentTypeLabel);
        ptkpBox.setItemLabelGenerator(PtkpStatus::label);
        jkkClassField.setMin(1);
        jkkClassField.setMax(5);
        jkkClassField.setValue(1);
        openMonthsField.setMin(0);
        openMonthsField.setMax(11);
        openMonthsField.setValue(0);

        hasNpwpCheck.addValueChangeListener(e -> npwpField.setVisible(Boolean.TRUE.equals(e.getValue())));
        createAccountCheck.addValueChangeListener(e -> accountUsernameField.setVisible(Boolean.TRUE.equals(e.getValue())));

        fullNameField.addValueChangeListener(e -> markDirty(e.isFromClient()));
        positionField.addValueChangeListener(e -> markDirty(e.isFromClient()));
        bankNameField.addValueChangeListener(e -> markDirty(e.isFromClient()));
        bankHolderField.addValueChangeListener(e -> markDirty(e.isFromClient()));
        deptBox.addValueChangeListener(e -> markDirty(e.isFromClient()));
        empTypeBox.addValueChangeListener(e -> markDirty(e.isFromClient()));
        ptkpBox.addValueChangeListener(e -> markDirty(e.isFromClient()));
        joinDatePicker.addValueChangeListener(e -> markDirty(e.isFromClient()));
        endDatePicker.addValueChangeListener(e -> markDirty(e.isFromClient()));
    }

    private void markDirty(boolean fromClient) {
        if (fromClient) {
            dirty = true;
        }
    }

    private Div buildPersonalPane() {
        FormLayout form = new FormLayout(fullNameField, bankNameField, bankHolderField);
        Div wrap = new Div(form, sensitivePanel);
        Paragraph editNote = new Paragraph("Untuk karyawan yang sudah tersimpan, isi medan berikut hanya jika ingin mengubah NIK/NPWP/Nomor Rekening.");
        editNote.addClassName("pr-small");
        FormLayout sensitiveEdit = new FormLayout(nikField, bankAccountNoField);
        wrap.add(editNote, sensitiveEdit);
        return wrap;
    }

    private Div buildEmploymentPane() {
        FormLayout form = new FormLayout(deptBox, positionField, empTypeBox, joinDatePicker, endDatePicker);
        return new Div(form, deactivateActions);
    }

    private Div buildCompensationPane() {
        Button addAllowBtn = new Button("Tambah Tunjangan", e -> openAllowanceDialog());
        addAllowBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        allowanceActions.add(addAllowBtn);

        allowanceGrid.addColumn(EmployeeAllowance::getName).setHeader("Nama Tunjangan").setAutoWidth(true);
        allowanceGrid.addColumn(a -> a.getKind() == AllowanceKind.FIXED_MONTHLY ? "Tetap Bulanan" : "Per Hari Hadir").setHeader("Jenis");
        allowanceGrid.addColumn(a -> presenter.rupiah(a.getAmount())).setHeader("Jumlah");
        allowanceGrid.addColumn(a -> a.isTaxable() ? "Ya" : "Tidak").setHeader("Kena Pajak");
        allowanceGrid.addComponentColumn(a -> {
            Button rm = new Button("Hapus", e -> {
                editableAllowances.remove(a);
                allowanceGrid.setItems(editableAllowances);
                if (currentEmployee != null) {
                    try {
                        employeeUseCase.saveAllowances(actor, currentEmployee.getId(), editableAllowances);
                        UiHelpers.notifySuccess("Daftar tunjangan diperbarui.");
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                    }
                }
            });
            rm.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);
            return rm;
        }).setHeader("Aksi");
        allowanceGrid.setAllRowsVisible(true);

        salaryGrid.addColumn(s -> presenter.date(s.getEffectiveFrom())).setHeader("Berlaku Mulai");
        salaryGrid.addColumn(s -> presenter.rupiah(s.getBasicSalary())).setHeader("Gaji Pokok");
        salaryGrid.addColumn(SalaryRecord::getReason).setHeader("Alasan");
        salaryGrid.setAllRowsVisible(true);

        Button changeSalaryBtn = new Button("Ubah Gaji Pokok", e -> openChangeSalaryDialog());
        changeSalaryBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        salaryActions.add(changeSalaryBtn);

        Div wrap = new Div(
                initialSalaryField,
                salaryActions,
                new H2("Riwayat Gaji Pokok"),
                salaryGrid,
                new H2("Daftar Tunjangan"),
                allowanceActions,
                allowanceGrid
        );
        return wrap;
    }

    private Div buildTaxPane() {
        FormLayout taxForm = new FormLayout(
                ptkpBox, jkkClassField, hasNpwpCheck, npwpField,
                bpjsKesCheck, bpjsJhtCheck, bpjsJpCheck
        );
        Button saveOpeningBtn = new Button("Simpan Saldo Awal Tahun Berjalan", e -> saveOpeningBalance());
        saveOpeningBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        FormLayout obForm = new FormLayout(openMonthsField, openGrossField, openJhtJpField, openPphField);
        openingBalanceWrap.add(new H2("Saldo Awal Migrasi Tengah Tahun (Opsional)"), obForm, saveOpeningBtn);
        return new Div(taxForm, openingBalanceWrap);
    }

    private Div buildAccountPane() {
        accountUsernameField.setVisible(false);
        accountCreateWrap.add(createAccountCheck, accountUsernameField);
        return new Div(accountCreateWrap, accountLinkedInfo);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        String rawId = event.getRouteParameters().get("id").orElse("new");
        List<Department> departments = departmentUseCase.listAll();
        deptBox.setItems(departments);
        dirty = false;
        bypassUnsavedGuard = false;

        if ("new".equalsIgnoreCase(rawId)) {
            setupCreateMode(departments);
        } else {
            try {
                int id = Integer.parseInt(rawId);
                loadExistingEmployee(id, departments);
            } catch (NumberFormatException | DomainException ex) {
                UiHelpers.notifyError("Data karyawan tidak ditemukan.");
                event.forwardTo("employees");
            }
        }
    }

    private void setupCreateMode(List<Department> departments) {
        currentEmployee = null;
        headerWrap.removeAll();
        headerWrap.add(new PageHeader("Tambah Karyawan", "Isi data kepegawaian, gaji awal, dan akun.", saveBtn)
                .withBreadcrumb("Karyawan", EmployeesView.class, "Baru"));

        sensitivePanel.removeAll();
        deactivateActions.removeAll();
        salaryActions.setVisible(false);
        salaryGrid.setVisible(false);
        initialSalaryField.setVisible(true);
        openingBalanceWrap.setVisible(false);
        accountCreateWrap.setVisible(true);
        accountLinkedInfo.setVisible(false);

        fullNameField.clear();
        nikField.clear();
        nikField.setPlaceholder("");
        npwpField.clear();
        npwpField.setPlaceholder("");
        bankNameField.setValue("BCA");
        bankAccountNoField.clear();
        bankAccountNoField.setPlaceholder("");
        bankHolderField.clear();
        if (!departments.isEmpty()) {
            deptBox.setValue(departments.getFirst());
        }
        positionField.clear();
        empTypeBox.setValue(EmploymentType.TETAP);
        joinDatePicker.setValue(LocalDate.now(clock));
        endDatePicker.clear();
        ptkpBox.setValue(PtkpStatus.TK0);
        hasNpwpCheck.setValue(false);
        npwpField.setVisible(false);
        bpjsKesCheck.setValue(true);
        bpjsJhtCheck.setValue(true);
        bpjsJpCheck.setValue(true);
        jkkClassField.setValue(1);
        initialSalaryField.setValue(5_000_000L);
        editableAllowances.clear();
        allowanceGrid.setItems(editableAllowances);
        createAccountCheck.setValue(false);
        accountUsernameField.clear();
    }

    private void loadExistingEmployee(int id, List<Department> departments) {
        EmployeeUseCase.EmployeeDetail detail = employeeUseCase.get(actor, id);
        currentEmployee = detail.employee();

        headerWrap.removeAll();
        PageHeader ph = new PageHeader(
                currentEmployee.getEmployeeNo() + " - " + currentEmployee.getFullName(),
                currentEmployee.getPositionTitle(),
                StatusBadge.forEmployee(currentEmployee.getStatus()),
                saveBtn
        ).withBreadcrumb("Karyawan", EmployeesView.class, currentEmployee.getEmployeeNo());
        headerWrap.add(ph);

        fullNameField.setValue(currentEmployee.getFullName());
        bankNameField.setValue(currentEmployee.getBankName());
        bankHolderField.setValue(currentEmployee.getBankAccountHolder());
        nikField.clear();
        nikField.setPlaceholder("Kosongkan jika tidak diubah (" + presenter.maskNik(currentEmployee.getNik()) + ")");
        npwpField.clear();
        npwpField.setPlaceholder("Kosongkan jika tidak diubah (" + presenter.maskNpwp(currentEmployee.getNpwp()) + ")");
        bankAccountNoField.clear();
        bankAccountNoField.setPlaceholder("Kosongkan jika tidak diubah (" + presenter.maskAccount(currentEmployee.getBankAccountNo()) + ")");

        sensitivePanel.removeAll();
        Paragraph warn = new Paragraph("Data ini disamarkan. Menampilkannya akan tercatat di log audit.");
        warn.addClassName("pr-small");
        sensitivePanel.add(
                warn,
                new SensitiveText("NIK", presenter.maskNik(currentEmployee.getNik()),
                        detail.canRevealSensitive() ? () -> employeeUseCase.revealSensitive(actor, id).nik() : null),
                new SensitiveText("NPWP", presenter.maskNpwp(currentEmployee.getNpwp()),
                        detail.canRevealSensitive() && currentEmployee.isHasNpwp()
                                ? () -> employeeUseCase.revealSensitive(actor, id).npwp() : null),
                new SensitiveText("Nomor Rekening", presenter.maskAccount(currentEmployee.getBankAccountNo()),
                        detail.canRevealSensitive() ? () -> employeeUseCase.revealSensitive(actor, id).bankAccountNo() : null)
        );

        departments.stream().filter(d -> d.getId() == currentEmployee.getDepartmentId()).findFirst().ifPresent(deptBox::setValue);
        positionField.setValue(currentEmployee.getPositionTitle());
        empTypeBox.setValue(currentEmployee.getEmploymentType());
        joinDatePicker.setValue(currentEmployee.getJoinDate());
        endDatePicker.setValue(currentEmployee.getEndDate());

        deactivateActions.removeAll();
        if (currentEmployee.getStatus() == EmployeeStatus.ACTIVE) {
            Button deactBtn = new Button("Nonaktifkan Karyawan", e -> openDeactivateDialog());
            deactBtn.addThemeVariants(ButtonVariant.LUMO_ERROR);
            deactivateActions.add(deactBtn);
        }

        initialSalaryField.setVisible(false);
        salaryActions.setVisible(true);
        salaryGrid.setVisible(true);
        salaryGrid.setItems(employeeUseCase.findSalaryHistory(actor, id));

        editableAllowances.clear();
        editableAllowances.addAll(employeeUseCase.findAllowances(actor, id));
        allowanceGrid.setItems(editableAllowances);

        ptkpBox.setValue(currentEmployee.getPtkpStatus());
        hasNpwpCheck.setValue(currentEmployee.isHasNpwp());
        npwpField.setVisible(currentEmployee.isHasNpwp());
        bpjsKesCheck.setValue(currentEmployee.isBpjsKesehatan());
        bpjsJhtCheck.setValue(currentEmployee.isBpjsJht());
        bpjsJpCheck.setValue(currentEmployee.isBpjsJp());
        jkkClassField.setValue(currentEmployee.getJkkRiskClass());

        openingBalanceWrap.setVisible(true);
        int curYear = LocalDate.now(clock).getYear();
        OpeningBalance ob = employeeUseCase.findOpeningBalance(actor, id, curYear).orElse(null);
        openMonthsField.setValue(ob == null ? 0 : ob.getMonthsCovered());
        openGrossField.setValue(ob == null ? 0L : ob.getGrossIncome());
        openJhtJpField.setValue(ob == null ? 0L : ob.getEmployeeJhtJp());
        openPphField.setValue(ob == null ? 0L : ob.getPph21Paid());

        accountCreateWrap.setVisible(false);
        accountLinkedInfo.setVisible(true);
        accountLinkedInfo.setText(currentEmployee.getUserId() == null
                ? "Belum tertaut ke akun pengguna."
                : "Tertaut ke akun pengguna ID #" + currentEmployee.getUserId());
    }

    private void saveEmployee() {
        try {
            Department dept = deptBox.getValue();
            if (dept == null) {
                UiHelpers.notifyError("Pilih departemen terlebih dahulu.");
                return;
            }
            if (currentEmployee == null) {
                long sal = initialSalaryField.getValue() == null ? 0L : initialSalaryField.getValue();
                EmployeeUseCase.EmployeeDraft draft = new EmployeeUseCase.EmployeeDraft(
                        fullNameField.getValue(),
                        dept.getId(),
                        positionField.getValue(),
                        empTypeBox.getValue(),
                        joinDatePicker.getValue(),
                        endDatePicker.getValue(),
                        ptkpBox.getValue(),
                        Boolean.TRUE.equals(hasNpwpCheck.getValue()),
                        npwpField.getValue(),
                        nikField.getValue(),
                        bankNameField.getValue(),
                        bankAccountNoField.getValue(),
                        bankHolderField.getValue(),
                        Boolean.TRUE.equals(bpjsKesCheck.getValue()),
                        Boolean.TRUE.equals(bpjsJhtCheck.getValue()),
                        Boolean.TRUE.equals(bpjsJpCheck.getValue()),
                        jkkClassField.getValue() == null ? 1 : jkkClassField.getValue(),
                        sal,
                        editableAllowances,
                        Boolean.TRUE.equals(createAccountCheck.getValue()),
                        accountUsernameField.getValue()
                );
                EmployeeUseCase.CreatedEmployee created = employeeUseCase.create(actor, draft);
                dirty = false;
                bypassUnsavedGuard = true;
                if (created.temporaryPassword() != null) {
                    showTempAccountPassword(created.temporaryPassword(), created.employee().getId());
                } else {
                    UiHelpers.notifySuccess("Karyawan " + created.employee().getEmployeeNo() + " disimpan.");
                    getUI().ifPresent(ui -> ui.navigate("employees/" + created.employee().getId()));
                }
            } else {
                String nik = isBlank(nikField.getValue()) ? currentEmployee.getNik() : nikField.getValue();
                String npwp = isBlank(npwpField.getValue()) ? currentEmployee.getNpwp() : npwpField.getValue();
                String bankNo = isBlank(bankAccountNoField.getValue()) ? currentEmployee.getBankAccountNo() : bankAccountNoField.getValue();
                employeeUseCase.update(actor, currentEmployee.getId(), new EmployeeUseCase.EmployeeUpdateCommand(
                        fullNameField.getValue(),
                        dept.getId(),
                        positionField.getValue(),
                        empTypeBox.getValue(),
                        joinDatePicker.getValue(),
                        endDatePicker.getValue(),
                        currentEmployee.getStatus(),
                        ptkpBox.getValue(),
                        Boolean.TRUE.equals(hasNpwpCheck.getValue()),
                        npwp,
                        nik,
                        bankNameField.getValue(),
                        bankNo,
                        bankHolderField.getValue(),
                        Boolean.TRUE.equals(bpjsKesCheck.getValue()),
                        Boolean.TRUE.equals(bpjsJhtCheck.getValue()),
                        Boolean.TRUE.equals(bpjsJpCheck.getValue()),
                        jkkClassField.getValue() == null ? 1 : jkkClassField.getValue(),
                        currentEmployee.getVersion()
                ));
                dirty = false;
                UiHelpers.notifySuccess("Perubahan data karyawan disimpan.");
                loadExistingEmployee(currentEmployee.getId(), departmentUseCase.listAll());
            }
        } catch (ConflictException ex) {
            showConflictDialog(ex.getMessage());
        } catch (DomainException ex) {
            UiHelpers.notifyError(ex.getMessage());
        }
    }

    private void showTempAccountPassword(String tempPass, int employeeId) {
        Dialog d = new Dialog();
        d.setHeaderTitle("Akun Karyawan Dibuat");
        TextField tf = new TextField("Kata sandi sementara");
        tf.setValue(tempPass);
        tf.setReadOnly(true);
        tf.setWidthFull();
        d.add(new Paragraph("Berikan kata sandi sementara ini kepada karyawan."), tf);
        Button ok = new Button("Lanjut ke Detail Karyawan", e -> {
            d.close();
            getUI().ifPresent(ui -> ui.navigate("employees/" + employeeId));
        });
        ok.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(ok);
        d.open();
    }

    private void showConflictDialog(String msg) {
        new ConfirmActionDialog(
                "Konflik Data",
                msg,
                "Muat Ulang Data",
                false,
                null,
                () -> loadExistingEmployee(currentEmployee.getId(), departmentUseCase.listAll())
        ).open();
    }

    private void openChangeSalaryDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Ubah Gaji Pokok");
        DatePicker eff = new DatePicker("Tanggal Efektif (Harus Tanggal 1)");
        eff.setValue(LocalDate.now(clock).withDayOfMonth(1));
        MoneyField amount = new MoneyField("Gaji Pokok Baru");
        TextField reason = new TextField("Alasan Perubahan");
        d.add(new VerticalLayout(eff, amount, reason));
        Button cancel = new Button("Batal", e -> d.close());
        Button ok = new Button("Simpan Gaji", e -> {
            try {
                long amt = amount.getValue() == null ? 0L : amount.getValue();
                employeeUseCase.changeSalary(actor, currentEmployee.getId(), eff.getValue(), amt, reason.getValue());
                d.close();
                salaryGrid.setItems(employeeUseCase.findSalaryHistory(actor, currentEmployee.getId()));
                UiHelpers.notifySuccess("Riwayat gaji pokok ditambahkan.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        ok.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(cancel, ok);
        d.open();
    }

    private void openAllowanceDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Tambah Tunjangan");
        TextField name = new TextField("Nama Tunjangan");
        ComboBox<AllowanceKind> kind = new ComboBox<>("Jenis", AllowanceKind.values());
        kind.setItemLabelGenerator(k -> k == AllowanceKind.FIXED_MONTHLY ? "Tetap Bulanan" : "Per Hari Hadir");
        kind.setValue(AllowanceKind.FIXED_MONTHLY);
        MoneyField amt = new MoneyField("Jumlah");
        Checkbox taxable = new Checkbox("Kena Pajak PPh 21", true);
        d.add(new VerticalLayout(name, kind, amt, taxable));
        Button cancel = new Button("Batal", e -> d.close());
        Button ok = new Button("Tambah", e -> {
            try {
                long v = amt.getValue() == null ? 0L : amt.getValue();
                editableAllowances.add(new EmployeeAllowance(
                        0,
                        currentEmployee == null ? 0 : currentEmployee.getId(),
                        name.getValue(),
                        kind.getValue(),
                        v,
                        Boolean.TRUE.equals(taxable.getValue())
                ));
                allowanceGrid.setItems(editableAllowances);
                if (currentEmployee != null) {
                    employeeUseCase.saveAllowances(actor, currentEmployee.getId(), editableAllowances);
                    UiHelpers.notifySuccess("Tunjangan disimpan.");
                } else {
                    dirty = true;
                }
                d.close();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        ok.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(cancel, ok);
        d.open();
    }

    private void openDeactivateDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Nonaktifkan Karyawan");
        DatePicker lastDay = new DatePicker("Hari Kerja Terakhir");
        lastDay.setValue(LocalDate.now(clock));
        d.add(lastDay);
        Button cancel = new Button("Batal", e -> d.close());
        Button ok = new Button("Nonaktifkan", e -> {
            try {
                employeeUseCase.deactivate(actor, currentEmployee.getId(), lastDay.getValue(), currentEmployee.getVersion());
                d.close();
                UiHelpers.notifySuccess("Karyawan dinonaktifkan.");
                loadExistingEmployee(currentEmployee.getId(), departmentUseCase.listAll());
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        ok.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_ERROR);
        d.getFooter().add(cancel, ok);
        d.open();
    }

    private void saveOpeningBalance() {
        if (currentEmployee == null) {
            return;
        }
        try {
            int yr = LocalDate.now(clock).getYear();
            int m = openMonthsField.getValue() == null ? 0 : openMonthsField.getValue();
            long g = openGrossField.getValue() == null ? 0L : openGrossField.getValue();
            long j = openJhtJpField.getValue() == null ? 0L : openJhtJpField.getValue();
            long p = openPphField.getValue() == null ? 0L : openPphField.getValue();
            employeeUseCase.saveOpeningBalance(actor, currentEmployee.getId(), yr, m, g, j, p);
            UiHelpers.notifySuccess("Saldo awal tahun " + yr + " disimpan.");
        } catch (DomainException ex) {
            UiHelpers.notifyError(ex.getMessage());
        }
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        if (dirty && !bypassUnsavedGuard) {
            BeforeLeaveEvent.ContinueNavigationAction action = event.postpone();
            new ConfirmActionDialog(
                    "Perubahan Belum Disimpan",
                    "Ada perubahan pada formulir karyawan yang belum disimpan. Tetap tinggalkan halaman ini?",
                    "Tinggalkan Halaman",
                    true,
                    null,
                    () -> {
                        dirty = false;
                        action.proceed();
                    }
            ).open();
        }
    }

    private static void showPane(List<Div> panes, int selected) {
        for (int i = 0; i < panes.size(); i++) {
            panes.get(i).setVisible(i == selected);
        }
    }

    private static boolean isBlank(String val) {
        return val == null || val.isBlank();
    }
}
