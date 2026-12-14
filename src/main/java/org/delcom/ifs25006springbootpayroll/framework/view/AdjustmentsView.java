package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.AdjustmentDraft;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ConfirmActionDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.component.MoneyField;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AdjustmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Manajemen penyesuaian gaji bulanan seperti bonus, THR, penggantian biaya, dan potongan kasbon.
 */
@Route(value = "adjustments", layout = MainLayout.class)
@PageTitle("Penyesuaian - Sistem Penggajian")
public class AdjustmentsView extends VerticalLayout implements BeforeEnterObserver {

    private final AdjustmentUseCase adjustmentUseCase;
    private final EmployeeUseCase employeeUseCase;
    private final AiAssistantUseCase aiAssistantUseCase;
    private final IPayrollRepository payrollRepository;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;

    private final Select<Integer> yearSelect = new Select<>();
    private final Select<Integer> monthSelect = new Select<>();
    private final Div lockedBanner = new Div();
    private final Button aiImportBtn = new Button("Impor Teks (AI)");
    private final Button addBtn = new Button("Tambah Penyesuaian");
    private final Grid<Adjustment> grid = new Grid<>(Adjustment.class, false);
    private Map<Integer, Employee> empById = Map.of();
    private User actor;
    private boolean locked;

    public AdjustmentsView(
            AdjustmentUseCase adjustmentUseCase,
            EmployeeUseCase employeeUseCase,
            AiAssistantUseCase aiAssistantUseCase,
            IPayrollRepository payrollRepository,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.adjustmentUseCase = adjustmentUseCase;
        this.employeeUseCase = employeeUseCase;
        this.aiAssistantUseCase = aiAssistantUseCase;
        this.payrollRepository = payrollRepository;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        YearMonth now = YearMonth.now(clock);
        yearSelect.setLabel("Tahun");
        yearSelect.setItems(now.getYear() - 1, now.getYear(), now.getYear() + 1);
        yearSelect.setValue(now.getYear());

        monthSelect.setLabel("Bulan");
        monthSelect.setItems(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        monthSelect.setItemLabelGenerator(m -> presenter.periodLabel(2026, m).replace(" 2026", ""));
        monthSelect.setValue(now.getMonthValue());

        yearSelect.addValueChangeListener(e -> loadPeriod());
        monthSelect.addValueChangeListener(e -> loadPeriod());

        aiImportBtn.setId("adjustment-ai-import");
        aiImportBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        aiImportBtn.addClickListener(e -> openAiImportDialog());

        addBtn.setId("adjustment-add");
        addBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addBtn.addClickListener(e -> openDialog(null));

        add(new PageHeader("Penyesuaian Bulanan", "Tambah bonus, THR, reimburse, atau potongan karyawan.", aiImportBtn, addBtn));

        lockedBanner.setWidthFull();
        lockedBanner.addClassName("pr-banner");
        lockedBanner.addClassName("pr-banner-warn");
        lockedBanner.setText("Periode ini sudah dikunci. Koreksi dicatat sebagai penyesuaian di periode berikutnya.");
        lockedBanner.setVisible(false);

        grid.addColumn(a -> {
            Employee emp = empById.get(a.getEmployeeId());
            return emp == null ? "#" + a.getEmployeeId() : emp.getEmployeeNo() + " - " + emp.getFullName();
        }).setHeader("Karyawan").setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(a -> a.getKind() == AdjustmentKind.EARNING ? "Penambahan" : "Potongan").setHeader("Jenis");
        grid.addColumn(Adjustment::getName).setHeader("Keterangan").setAutoWidth(true);
        grid.addColumn(a -> presenter.rupiah(a.getAmount())).setHeader("Jumlah");
        grid.addColumn(a -> a.isTaxable() ? "Ya" : "Tidak").setHeader("Kena Pajak");
        grid.addComponentColumn(a -> {
            Button edit = new Button("Ubah", e -> openDialog(a));
            edit.setEnabled(!locked);
            edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
            Button del = new Button("Hapus", e -> confirmDelete(a));
            del.setEnabled(!locked);
            del.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);
            return new HorizontalLayout(edit, del);
        }).setHeader("Aksi").setAutoWidth(true);
        grid.setAllRowsVisible(true);

        add(lockedBanner, new PageCard(new HorizontalLayout(yearSelect, monthSelect), grid));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        loadPeriod();
    }

    private void loadPeriod() {
        if (actor == null || yearSelect.getValue() == null || monthSelect.getValue() == null) {
            return;
        }
        int year = yearSelect.getValue();
        int month = monthSelect.getValue();
        Optional<PayrollRun> runOpt = payrollRepository.findByPeriod(year, month);
        locked = runOpt.isPresent() && runOpt.get().getStatus().isLocked();
        lockedBanner.setVisible(locked);
        aiImportBtn.setEnabled(!locked);
        addBtn.setEnabled(!locked);

        List<Employee> allEmps = employeeUseCase.search(actor, new EmployeeFilter(null, null, null), 0, 500);
        empById = allEmps.stream().collect(Collectors.toMap(Employee::getId, e -> e));
        grid.setItems(adjustmentUseCase.listByPeriod(actor, year, month));
    }

    private void openDialog(Adjustment existing) {
        Dialog d = new Dialog();
        d.setHeaderTitle(existing == null ? "Tambah Penyesuaian" : "Ubah Penyesuaian");

        List<Employee> active = employeeUseCase.search(actor, new EmployeeFilter(null, null, EmployeeStatus.ACTIVE), 0, 500);
        ComboBox<Employee> empBox = new ComboBox<>("Karyawan", active);
        empBox.setItemLabelGenerator(e -> e.getEmployeeNo() + " - " + e.getFullName());
        if (existing != null) {
            empBox.setValue(empById.get(existing.getEmployeeId()));
            empBox.setReadOnly(true);
        }

        ComboBox<AdjustmentKind> kindBox = new ComboBox<>("Jenis", AdjustmentKind.values());
        kindBox.setItemLabelGenerator(k -> k == AdjustmentKind.EARNING ? "Penambahan (Earning)" : "Potongan (Deduction)");
        kindBox.setValue(existing == null ? AdjustmentKind.EARNING : existing.getKind());

        TextField nameField = new TextField("Nama Komponen");
        if (existing != null) {
            nameField.setValue(existing.getName());
        }
        MoneyField amountField = new MoneyField("Jumlah");
        if (existing != null) {
            amountField.setValue(existing.getAmount());
        }
        Checkbox taxableCheck = new Checkbox("Kena Pajak PPh 21", existing == null || existing.isTaxable());
        TextField noteField = new TextField("Catatan (opsional)");
        if (existing != null && existing.getNote() != null) {
            noteField.setValue(existing.getNote());
        }

        Button thrBtn = new Button("Usulkan THR", e -> {
            Employee selected = empBox.getValue();
            if (selected == null) {
                UiHelpers.notifyError("Pilih karyawan terlebih dahulu.");
                return;
            }
            try {
                LocalDate ref = YearMonth.of(yearSelect.getValue(), monthSelect.getValue()).atEndOfMonth();
                long suggested = adjustmentUseCase.suggestThr(actor, selected.getId(), ref);
                kindBox.setValue(AdjustmentKind.EARNING);
                nameField.setValue("THR Keagamaan");
                amountField.setValue(suggested);
                taxableCheck.setValue(true);
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        thrBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);

        d.add(new VerticalLayout(empBox, kindBox, nameField, thrBtn, amountField, taxableCheck, noteField));

        Button cancel = new Button("Batal", e -> d.close());
        Button save = new Button("Simpan", e -> {
            try {
                long amt = amountField.getValue() == null ? 0L : amountField.getValue();
                if (existing == null) {
                    if (empBox.getValue() == null) {
                        UiHelpers.notifyError("Pilih karyawan terlebih dahulu.");
                        return;
                    }
                    adjustmentUseCase.add(
                            actor, empBox.getValue().getId(), yearSelect.getValue(), monthSelect.getValue(),
                            kindBox.getValue(), nameField.getValue(), amt,
                            Boolean.TRUE.equals(taxableCheck.getValue()), noteField.getValue()
                    );
                    UiHelpers.notifySuccess("Penyesuaian ditambahkan.");
                } else {
                    adjustmentUseCase.update(
                            actor, existing.getId(), kindBox.getValue(), nameField.getValue(), amt,
                            Boolean.TRUE.equals(taxableCheck.getValue()), noteField.getValue()
                    );
                    UiHelpers.notifySuccess("Penyesuaian diperbarui.");
                }
                d.close();
                loadPeriod();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(cancel, save);
        d.open();
    }

    private void confirmDelete(Adjustment adj) {
        new ConfirmActionDialog(
                "Hapus Penyesuaian",
                "Hapus komponen " + adj.getName() + " (" + presenter.rupiah(adj.getAmount()) + ")?",
                "Hapus",
                true,
                null,
                () -> {
                    try {
                        adjustmentUseCase.delete(actor, adj.getId());
                        UiHelpers.notifySuccess("Penyesuaian dihapus.");
                        loadPeriod();
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                    }
                }
        ).open();
    }

    private void openAiImportDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Impor Penyesuaian dari Catatan Teks (AI)");
        d.setWidth("min(760px, 95vw)");

        TextArea notesArea = new TextArea("Tempel catatan bonus/potongan (pakai nomor karyawan seperti EMP-0001)");
        notesArea.setWidthFull();
        notesArea.setMinHeight("130px");
        notesArea.setPlaceholder("EMP-0001 bonus proyek 1500000 kena pajak; EMP-0002 potongan kasbon 300000");

        Grid<AdjustmentDraft> previewGrid = new Grid<>(AdjustmentDraft.class, false);
        previewGrid.addColumn(AdjustmentDraft::employeeNo).setHeader("Nomor").setAutoWidth(true);
        previewGrid.addColumn(a -> a.kind() == AdjustmentKind.EARNING ? "Penambahan" : "Potongan").setHeader("Jenis");
        previewGrid.addColumn(AdjustmentDraft::name).setHeader("Keterangan").setFlexGrow(1);
        previewGrid.addColumn(a -> presenter.rupiah(a.amount())).setHeader("Jumlah");
        previewGrid.addColumn(a -> a.taxable() ? "Ya" : "Tidak").setHeader("Kena Pajak");
        previewGrid.setAllRowsVisible(true);
        previewGrid.setVisible(false);

        List<AdjustmentDraft> draftsHolder = new ArrayList<>();
        Button saveAllBtn = new Button("Simpan Draf Terpilih");
        saveAllBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveAllBtn.setEnabled(false);

        Button parseBtn = new Button("Ekstrak Draf (AI)", e -> {
            try {
                List<AdjustmentDraft> parsed = aiAssistantUseCase.parseAdjustmentNotes(actor, notesArea.getValue());
                draftsHolder.clear();
                draftsHolder.addAll(parsed);
                previewGrid.setItems(parsed);
                previewGrid.setVisible(!parsed.isEmpty());
                saveAllBtn.setEnabled(!parsed.isEmpty());
                UiHelpers.notifySuccess("Ditemukan " + parsed.size() + " draf penyesuaian untuk ditinjau.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        parseBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);

        saveAllBtn.addClickListener(e -> {
            Map<String, Employee> byNo = empById.values().stream()
                    .collect(Collectors.toMap(emp -> emp.getEmployeeNo().toUpperCase(), emp -> emp, (a, b) -> a));
            int saved = 0;
            try {
                for (AdjustmentDraft draft : draftsHolder) {
                    Employee emp = byNo.get(draft.employeeNo().toUpperCase());
                    if (emp != null && draft.amount() > 0 && !draft.name().isBlank()) {
                        adjustmentUseCase.add(actor, emp.getId(), yearSelect.getValue(), monthSelect.getValue(),
                                draft.kind(), draft.name(), draft.amount(), draft.taxable(), draft.note());
                        saved++;
                    }
                }
                d.close();
                loadPeriod();
                UiHelpers.notifySuccess("Berhasil menyimpan " + saved + " penyesuaian.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });

        d.add(new VerticalLayout(notesArea, parseBtn, previewGrid));
        d.getFooter().add(new Button("Batal", e -> d.close()), saveAllBtn);
        d.open();
    }
}
