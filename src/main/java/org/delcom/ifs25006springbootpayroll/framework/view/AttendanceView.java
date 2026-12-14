package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ConfirmActionDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pengelolaan absensi bulanan dan jam lembur dengan pengisian hadir penuh dan impor CSV.
 */
@Route(value = "attendance", layout = MainLayout.class)
@PageTitle("Absensi - Sistem Penggajian")
public class AttendanceView extends VerticalLayout implements BeforeEnterObserver {

    private static final class AttendanceRowModel {
        final Employee employee;
        int presentDays;
        int sickDays;
        int leaveDays;
        int absentDays;
        double weekdayOt;
        double restdayOt;

        AttendanceRowModel(Employee employee, AttendanceRecord rec) {
            this.employee = employee;
            if (rec != null) {
                this.presentDays = rec.getPresentDays();
                this.sickDays = rec.getSickDays();
                this.leaveDays = rec.getLeaveDays();
                this.absentDays = rec.getAbsentDays();
                this.weekdayOt = rec.getOvertimeWeekdayHours().doubleValue();
                this.restdayOt = rec.getOvertimeRestdayHours().doubleValue();
            }
        }
    }

    private final AttendanceUseCase attendanceUseCase;
    private final EmployeeUseCase employeeUseCase;
    private final IPayrollRepository payrollRepository;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;

    private final Select<Integer> yearSelect = new Select<>();
    private final Select<Integer> monthSelect = new Select<>();
    private final Div lockedBanner = new Div();
    private final Paragraph summaryText = new Paragraph();
    private final Button fillFullBtn = new Button("Isi hadir penuh untuk yang belum diisi");
    private final Button importBtn = new Button("Impor CSV");
    private final Button saveBtn = new Button("Simpan Semua Baris");
    private final Grid<AttendanceRowModel> grid = new Grid<>(AttendanceRowModel.class, false);
    private final List<AttendanceRowModel> currentRows = new ArrayList<>();
    private User actor;
    private boolean locked;

    public AttendanceView(
            AttendanceUseCase attendanceUseCase,
            EmployeeUseCase employeeUseCase,
            IPayrollRepository payrollRepository,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter,
            Clock clock
    ) {
        this.attendanceUseCase = attendanceUseCase;
        this.employeeUseCase = employeeUseCase;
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

        fillFullBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        fillFullBtn.addClickListener(e -> confirmFillFull());
        importBtn.addClickListener(e -> openImportDialog());

        saveBtn.setId("attendance-save");
        saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveBtn.addClickListener(e -> saveAllRows());

        add(new PageHeader("Absensi Bulanan", "Catat hari hadir, sakit, izin, alpha, dan jam lembur.", saveBtn));

        lockedBanner.addClassName("pr-banner");
        lockedBanner.addClassName("pr-banner-warn");
        lockedBanner.setText("Periode ini sudah dikunci. Koreksi dicatat sebagai penyesuaian di periode berikutnya.");
        lockedBanner.setVisible(false);

        summaryText.addClassName("pr-small");

        HorizontalLayout controls = new HorizontalLayout(yearSelect, monthSelect, fillFullBtn, importBtn);
        controls.setAlignItems(Alignment.END);
        controls.getStyle().set("flex-wrap", "wrap");

        configureGrid();
        add(lockedBanner, new PageCard(controls, summaryText, grid));
    }

    private void configureGrid() {
        grid.addColumn(r -> r.employee.getEmployeeNo()).setHeader("Nomor").setAutoWidth(true);
        grid.addColumn(r -> r.employee.getFullName()).setHeader("Nama").setAutoWidth(true).setFlexGrow(1);
        grid.addComponentColumn(r -> intCell(r.presentDays, "Hadir", v -> r.presentDays = v)).setHeader("Hadir").setWidth("100px");
        grid.addComponentColumn(r -> intCell(r.sickDays, "Sakit", v -> r.sickDays = v)).setHeader("Sakit").setWidth("95px");
        grid.addComponentColumn(r -> intCell(r.leaveDays, "Izin", v -> r.leaveDays = v)).setHeader("Izin").setWidth("95px");
        grid.addComponentColumn(r -> intCell(r.absentDays, "Alpha", v -> r.absentDays = v)).setHeader("Alpha").setWidth("95px");
        grid.addComponentColumn(r -> otCell(r.weekdayOt, "Lembur hari kerja", v -> r.weekdayOt = v)).setHeader("Lembur Kerja").setWidth("120px");
        grid.addComponentColumn(r -> otCell(r.restdayOt, "Lembur hari istirahat", v -> r.restdayOt = v)).setHeader("Lembur Libur").setWidth("120px");
        grid.setAllRowsVisible(true);
    }

    private IntegerField intCell(int val, String aria, java.util.function.IntConsumer onChange) {
        IntegerField f = new IntegerField();
        f.setAriaLabel(aria);
        f.setMin(0);
        f.setMax(31);
        f.setValue(val);
        f.setReadOnly(locked);
        f.setWidthFull();
        f.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                onChange.accept(e.getValue());
            }
        });
        return f;
    }

    private NumberField otCell(double val, String aria, java.util.function.DoubleConsumer onChange) {
        NumberField f = new NumberField();
        f.setAriaLabel(aria);
        f.setMin(0);
        f.setStep(0.5);
        f.setValue(val);
        f.setReadOnly(locked);
        f.setWidthFull();
        f.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                onChange.accept(e.getValue());
            }
        });
        return f;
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
        int workingDays = runOpt.map(PayrollRun::getWorkingDays).orElseGet(() -> AttendanceUseCase.countWeekdays(year, month));

        lockedBanner.setVisible(locked);
        fillFullBtn.setEnabled(!locked);
        importBtn.setEnabled(!locked);
        saveBtn.setEnabled(!locked);

        Map<Integer, AttendanceRecord> byEmp = attendanceUseCase.listByPeriod(actor, year, month).stream()
                .collect(Collectors.toMap(AttendanceRecord::getEmployeeId, Function.identity()));
        List<Employee> activeEmps = employeeUseCase.search(actor, new EmployeeFilter(null, null, EmployeeStatus.ACTIVE), 0, 500);

        currentRows.clear();
        for (Employee emp : activeEmps) {
            currentRows.add(new AttendanceRowModel(emp, byEmp.get(emp.getId())));
        }
        grid.setItems(currentRows);
        summaryText.setText("Periode " + presenter.periodLabel(year, month)
                + " | Hari kerja: " + workingDays
                + " | Tercatat: " + byEmp.size() + " dari " + activeEmps.size() + " karyawan aktif");
    }

    private void saveAllRows() {
        if (actor == null) {
            return;
        }
        saveBtn.setEnabled(false);
        try {
            int year = yearSelect.getValue();
            int month = monthSelect.getValue();
            for (AttendanceRowModel row : currentRows) {
                attendanceUseCase.upsert(
                        actor, row.employee.getId(), year, month,
                        row.presentDays, row.sickDays, row.leaveDays, row.absentDays,
                        BigDecimal.valueOf(row.weekdayOt), BigDecimal.valueOf(row.restdayOt)
                );
            }
            UiHelpers.notifySuccess("Absensi " + currentRows.size() + " karyawan disimpan.");
            loadPeriod();
        } catch (DomainException ex) {
            UiHelpers.notifyError(ex.getMessage());
            saveBtn.setEnabled(!locked);
        }
    }

    private void confirmFillFull() {
        int year = yearSelect.getValue();
        int month = monthSelect.getValue();
        new ConfirmActionDialog(
                "Isi Hadir Penuh Massal",
                "Semua karyawan aktif yang belum memiliki catatan absensi pada "
                        + presenter.periodLabel(year, month) + " akan diisi hadir penuh. Lanjutkan?",
                "Isi Hadir Penuh",
                false,
                null,
                () -> {
                    try {
                        int count = attendanceUseCase.fillFullPresence(actor, year, month);
                        UiHelpers.notifySuccess("Hadir penuh diisi untuk " + count + " karyawan.");
                        loadPeriod();
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                    }
                }
        ).open();
    }

    private void openImportDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Impor Absensi CSV");
        TextArea csvArea = new TextArea("Tempel data CSV (employeeNo;hadir;sakit;izin;alpha;lemburKerja;lemburLibur)");
        csvArea.setWidthFull();
        csvArea.setMinHeight("180px");
        csvArea.setPlaceholder("EMP-0001;22;0;0;0;2.5;0");
        d.add(csvArea);
        Button cancel = new Button("Batal", e -> d.close());
        Button ok = new Button("Impor", e -> {
            try {
                int count = attendanceUseCase.importCsv(actor, yearSelect.getValue(), monthSelect.getValue(), csvArea.getValue());
                d.close();
                UiHelpers.notifySuccess("Berhasil mengimpor " + count + " baris absensi.");
                loadPeriod();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        ok.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        d.getFooter().add(cancel, ok);
        d.open();
    }
}
