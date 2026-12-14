package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dialog pencarian cepat lintas halaman, karyawan, dan periode payroll sesuai izin peran.
 */
public class CommandPalette extends Dialog {

    private record Entry(VaadinIcon icon, String title, String subtitle, String route) {
    }

    private final TextField searchField = new TextField();
    private final VerticalLayout results = new VerticalLayout();
    private final EmployeeUseCase employeeUseCase;
    private final PayrollUseCase payrollUseCase;
    private final PayrollPresenter presenter;
    private User activeUser;

    public CommandPalette(
            EmployeeUseCase employeeUseCase,
            PayrollUseCase payrollUseCase,
            PayrollPresenter presenter
    ) {
        this.employeeUseCase = employeeUseCase;
        this.payrollUseCase = payrollUseCase;
        this.presenter = presenter;

        setHeaderTitle("Pencarian Cepat (Ctrl+K)");
        setWidth("min(560px, 94vw)");
        setCloseOnEsc(true);
        setCloseOnOutsideClick(true);

        searchField.setId("cmd-palette-input");
        searchField.setWidthFull();
        searchField.setPlaceholder("Cari halaman, nama karyawan, atau periode...");
        searchField.setAriaLabel("Kata kunci pencarian cepat");
        searchField.setPrefixComponent(VaadinIcon.SEARCH.create());
        searchField.setValueChangeMode(ValueChangeMode.EAGER);
        searchField.addValueChangeListener(e -> renderResults(e.getValue()));

        results.setPadding(false);
        results.setSpacing(false);
        results.setWidthFull();
        results.addClassName("pr-cmd-list");

        Button closeBtn = new Button("Tutup", e -> close());
        closeBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        getFooter().add(closeBtn);

        VerticalLayout body = new VerticalLayout(searchField, results);
        body.setPadding(false);
        body.setSpacing(true);
        add(body);
    }

    public void openFor(User user) {
        this.activeUser = user;
        searchField.clear();
        renderResults("");
        open();
        searchField.focus();
    }

    private void renderResults(String rawQuery) {
        results.removeAll();
        if (activeUser == null) {
            return;
        }
        String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        List<Entry> entries = new ArrayList<>();

        for (Entry nav : navEntriesFor(activeUser.getRole())) {
            if (q.isEmpty() || matches(nav, q)) {
                entries.add(nav);
            }
        }

        if (!q.isEmpty() && activeUser.getRole().can(Permission.VIEW_EMPLOYEES)) {
            List<Employee> employees = employeeUseCase.search(activeUser, new EmployeeFilter(q, null, null), 0, 5);
            for (Employee emp : employees) {
                entries.add(new Entry(
                        VaadinIcon.USER,
                        emp.getFullName(),
                        emp.getEmployeeNo() + " · " + emp.getPositionTitle(),
                        "employees/" + emp.getId()
                ));
            }
        }

        if (activeUser.getRole().can(Permission.VIEW_PAYROLL_RESULTS)) {
            List<PayrollRun> runs = payrollUseCase.listRuns(activeUser);
            int added = 0;
            for (PayrollRun run : runs) {
                String period = presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth());
                Entry runEntry = new Entry(
                        VaadinIcon.CALC_BOOK,
                        "Run Payroll " + period,
                        "Status: " + presenter.statusLabel(run.getStatus()),
                        "payroll/" + run.getId()
                );
                if ((q.isEmpty() && added < 3) || (!q.isEmpty() && matches(runEntry, q))) {
                    entries.add(runEntry);
                    added++;
                    if (added >= 5) {
                        break;
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            Span empty = new Span("Tidak ada hasil cocok untuk \"" + rawQuery + "\".");
            empty.addClassName("pr-small");
            results.add(empty);
            return;
        }

        for (Entry entry : entries) {
            Icon icon = entry.icon().create();
            icon.setSize("16px");
            icon.getElement().setAttribute("aria-hidden", "true");

            Span title = new Span(entry.title());
            title.getStyle().set("font-weight", "600");
            Span sub = new Span(entry.subtitle());
            sub.addClassName("pr-small");

            Div textWrap = new Div(title, sub);
            textWrap.getStyle().set("display", "flex").set("flex-direction", "column").set("text-align", "left");

            Button item = new Button(textWrap, e -> {
                close();
                getUI().ifPresent(ui -> ui.navigate(entry.route()));
            });
            item.setIcon(icon);
            item.setWidthFull();
            item.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            item.addClassName("pr-cmd-item");
            results.add(item);
        }
    }

    private static boolean matches(Entry entry, String q) {
        return entry.title().toLowerCase(Locale.ROOT).contains(q)
                || entry.subtitle().toLowerCase(Locale.ROOT).contains(q);
    }

    private static List<Entry> navEntriesFor(Role role) {
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(VaadinIcon.DASHBOARD, "Beranda", "Ringkasan payroll dan tugas utama", ""));
        if (role == Role.HR) {
            list.add(new Entry(VaadinIcon.USERS, "Karyawan", "Kelola data dan kontrak karyawan", "employees"));
            list.add(new Entry(VaadinIcon.PLUS_CIRCLE, "Tambah Karyawan", "Formulir pendaftaran karyawan baru", "employees/new"));
            list.add(new Entry(VaadinIcon.BUILDING, "Departemen", "Struktur departemen perusahaan", "departments"));
            list.add(new Entry(VaadinIcon.CALENDAR_CLOCK, "Absensi", "Input kehadiran dan lembur", "attendance"));
            list.add(new Entry(VaadinIcon.SLIDERS, "Penyesuaian", "Bonus, THR, dan potongan", "adjustments"));
        }
        if (role == Role.HR || role == Role.FINANCE) {
            list.add(new Entry(VaadinIcon.CALC_BOOK, "Run Payroll", "Daftar periode penggajian", "payroll"));
            list.add(new Entry(VaadinIcon.BAR_CHART, "Laporan", "Rekap departemen, PPh 21, BPJS", "reports"));
        }
        list.add(new Entry(VaadinIcon.FILE_TEXT_O, "Slip Saya", "Riwayat slip gaji pribadi", "my-payslips"));
        list.add(new Entry(VaadinIcon.USER_CARD, "Profil", "Akun dan keamanan kata sandi", "profile"));
        if (role == Role.ADMIN) {
            list.add(new Entry(VaadinIcon.KEY, "Pengguna", "Kelola akun dan peran", "users"));
            list.add(new Entry(VaadinIcon.COG, "Pusat Status AI", "Kesehatan endpoint, fitur AI, dan kill switch", "ai-status"));
        }
        if (role == Role.ADMIN || role == Role.HR || role == Role.FINANCE) {
            list.add(new Entry(VaadinIcon.SCALE, "Aturan", "Parameter TER, BPJS, dan lembur", "rules"));
        }
        if (role == Role.ADMIN || role == Role.FINANCE) {
            list.add(new Entry(VaadinIcon.RECORDS, "Audit Log", "Jejak aktivitas sistem", "audit"));
        }
        return list;
    }
}
