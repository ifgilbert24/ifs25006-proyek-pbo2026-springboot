package org.delcom.ifs25006springbootpayroll;

import com.github.mvysny.kaributesting.v10.LocatorJ;
import com.github.mvysny.kaributesting.v10.MockVaadin;
import com.github.mvysny.kaributesting.v10.Routes;
import com.github.mvysny.kaributesting.v10.mock.MockInstantiator;
import com.github.mvysny.kaributesting.v10.mock.MockService;
import com.github.mvysny.kaributesting.v10.mock.MockVaadinServlet;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.server.ServiceException;
import com.vaadin.flow.server.VaadinServletService;
import com.vaadin.flow.spring.SpringInstantiator;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.view.AdjustmentsView;
import org.delcom.ifs25006springbootpayroll.framework.view.AiStatusView;
import org.delcom.ifs25006springbootpayroll.framework.view.AttendanceView;
import org.delcom.ifs25006springbootpayroll.framework.view.AuditLogView;
import org.delcom.ifs25006springbootpayroll.framework.view.DashboardView;
import org.delcom.ifs25006springbootpayroll.framework.view.DepartmentsView;
import org.delcom.ifs25006springbootpayroll.framework.view.EmployeeFormView;
import org.delcom.ifs25006springbootpayroll.framework.view.EmployeesView;
import org.delcom.ifs25006springbootpayroll.framework.view.LoginView;
import org.delcom.ifs25006springbootpayroll.framework.view.PayrollRunDetailView;
import org.delcom.ifs25006springbootpayroll.framework.view.PayrollRunsView;
import org.delcom.ifs25006springbootpayroll.framework.view.PayslipDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.PayslipsView;
import org.delcom.ifs25006springbootpayroll.framework.view.ProfileView;
import org.delcom.ifs25006springbootpayroll.framework.view.ReportsView;
import org.delcom.ifs25006springbootpayroll.framework.view.RulesView;
import org.delcom.ifs25006springbootpayroll.framework.view.UsersView;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static com.github.mvysny.kaributesting.v10.LocatorJ._assertOne;
import static com.github.mvysny.kaributesting.v10.LocatorJ._click;
import static com.github.mvysny.kaributesting.v10.LocatorJ._get;
import static com.github.mvysny.kaributesting.v10.LocatorJ._setValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class PayrollUiFlowTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private AuthUseCase authUseCase;

    @Autowired
    private UserAdminUseCase userAdminUseCase;

    @Autowired
    private DepartmentUseCase departmentUseCase;

    @Autowired
    private EmployeeUseCase employeeUseCase;

    @Autowired
    private AttendanceUseCase attendanceUseCase;

    @Autowired
    private PayrollUseCase payrollUseCase;

    @Autowired
    private IUserRepository userRepository;

    @Autowired
    private Clock clock;

    @BeforeEach
    void setupVaadin() {
        Routes routes = new Routes().autoDiscoverViews("org.delcom.ifs25006springbootpayroll.framework.view");
        MockVaadinServlet servlet = new MockVaadinServlet(routes) {
            @Override
            protected VaadinServletService createServletService(DeploymentConfiguration deploymentConfiguration) throws ServiceException {
                MockService service = new MockService(this, deploymentConfiguration, UI::new) {
                    private Instantiator cached;

                    @Override
                    public Instantiator getInstantiator() {
                        if (cached == null) {
                            cached = MockInstantiator.create(new SpringInstantiator(this, applicationContext));
                        }
                        return cached;
                    }
                };
                service.init();
                routes.register(service.getContext());
                return service;
            }
        };
        MockVaadin.setup(UI::new, servlet);
    }

    @AfterEach
    void tearDownVaadin() {
        MockVaadin.tearDown();
    }

    private void loginViaUi(String username, String password) {
        UI.getCurrent().navigate("login");
        _assertOne(LoginView.class);
        _setValue(_get(TextField.class, s -> s.withId("login-username")), username);
        _setValue(_get(PasswordField.class, s -> s.withId("login-password")), password);
        _click(_get(Button.class, s -> s.withId("login-submit")));
    }

    @Test
    void loginRoleGuardsForcedPasswordChangeAndFullPayrollViews() {
        // 1. Belum login diarahkan ke LoginView; login salah tampil pesan generik
        UI.getCurrent().navigate("");
        _assertOne(LoginView.class);
        _setValue(_get(TextField.class, s -> s.withId("login-username")), "admin");
        _setValue(_get(PasswordField.class, s -> s.withId("login-password")), "Salah123");
        _click(_get(Button.class, s -> s.withId("login-submit")));
        _assertOne(LoginView.class);
        assertTrue(LocatorJ._find(Paragraph.class).stream()
                .anyMatch(p -> "Username atau kata sandi salah.".equals(p.getText())));

        // 2. Admin masuk -> akses Users, Rules, Audit; ditolak ke /payroll
        loginViaUi("admin", "AdminPayroll2026");
        _assertOne(DashboardView.class);
        UI.getCurrent().navigate("users");
        _assertOne(UsersView.class);
        UI.getCurrent().navigate("rules");
        _assertOne(RulesView.class);
        _click(_get(Button.class, s -> s.withId("rule-ai-simulate")));
        Dialog simDialog = _get(Dialog.class);
        _click(_get(simDialog, Button.class, s -> s.withText("Tutup")));
        UI.getCurrent().navigate("audit");
        _assertOne(AuditLogView.class);
        _click(_get(Button.class, s -> s.withId("audit-ai-summarize")));
        UI.getCurrent().navigate("ai-status");
        _assertOne(AiStatusView.class);
        _click(_get(Button.class, s -> s.withId("ai-ping-btn")));
        _click(_get(Button.class, s -> s.withId("cmd-palette-btn")));
        Dialog cmdDlg = _get(Dialog.class);
        _click(_get(cmdDlg, Button.class, s -> s.withText("Tutup")));
        _click(_get(Button.class, s -> s.withId("ai-copilot-toggle")));
        assertFalse(_get(TextField.class, s -> s.withId("ai-copilot-input")).isEnabled());
        _click(_get(Button.class, s -> s.withId("ai-copilot-toggle")));
        UI.getCurrent().navigate("payroll");
        _assertOne(DashboardView.class);

        User admin = userRepository.findByUsername("admin").orElseThrow();
        String hrUserName = "ui.hr." + System.nanoTime();
        UserAdminUseCase.CreatedUser hrCreated = userAdminUseCase.create(admin, hrUserName, "Rina UI", Role.HR);
        String finUserName = "ui.fin." + System.nanoTime();
        UserAdminUseCase.CreatedUser finCreated = userAdminUseCase.create(admin, finUserName, "Budi UI", Role.FINANCE);
        authUseCase.changePassword(finCreated.user().getId(), finCreated.temporaryPassword(), "FinPass2026");

        _click(_get(Button.class, s -> s.withId("nav-logout")));
        _assertOne(LoginView.class);

        // 3. HR dengan mustChangePassword dipaksa ke /profile sampai sandi diganti
        loginViaUi(hrUserName, hrCreated.temporaryPassword());
        _assertOne(ProfileView.class);
        UI.getCurrent().navigate("");
        _assertOne(ProfileView.class);

        _setValue(_get(PasswordField.class, s -> s.withId("password-current")), hrCreated.temporaryPassword());
        _setValue(_get(PasswordField.class, s -> s.withId("password-new")), "HrPass2026");
        _click(_get(Button.class, s -> s.withId("password-save")));

        // 4. HR membuka menu Departemen, Karyawan, Absensi, Penyesuaian, Run Payroll & hitung run
        Department dept = departmentUseCase.create(hrCreated.user(), "Produk-" + System.nanoTime());
        String empAccount = "ui.emp." + System.nanoTime();
        EmployeeUseCase.CreatedEmployee empCreated = employeeUseCase.create(hrCreated.user(), new EmployeeUseCase.EmployeeDraft(
                "Sari UI", dept.getId(), "Desainer", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 1), null, PtkpStatus.K0, true, "1234567890123456",
                "3171234567890" + (100 + (int) (System.nanoTime() % 899)), "BCA", "1234567890", "Sari UI",
                true, true, true, 1, 10_000_000L, List.of(), true, empAccount
        ));
        Employee sari = empCreated.employee();
        User empUser = userRepository.findByUsername(empAccount).orElseThrow();
        authUseCase.changePassword(empUser.getId(), empCreated.temporaryPassword(), "EmpPass2026");

        YearMonth period = YearMonth.now(clock);
        int wd = AttendanceUseCase.countWeekdays(period.getYear(), period.getMonthValue());
        attendanceUseCase.fillFullPresence(hrCreated.user(), period.getYear(), period.getMonthValue());
        PayrollRun run = payrollUseCase.listRuns(hrCreated.user()).stream()
                .filter(r -> r.getPeriodYear() == period.getYear() && r.getPeriodMonth() == period.getMonthValue())
                .findFirst()
                .orElseGet(() -> payrollUseCase.createRun(hrCreated.user(), period.getYear(), period.getMonthValue(), wd));

        UI.getCurrent().navigate("departments");
        _assertOne(DepartmentsView.class);
        UI.getCurrent().navigate("employees");
        _assertOne(EmployeesView.class);
        _click(_get(Button.class, s -> s.withId("employee-density-toggle")));
        UI.getCurrent().navigate("employees/" + sari.getId());
        _assertOne(EmployeeFormView.class);
        UI.getCurrent().navigate("attendance");
        _assertOne(AttendanceView.class);
        UI.getCurrent().navigate("adjustments");
        _assertOne(AdjustmentsView.class);

        // HR ditolak dari /users
        UI.getCurrent().navigate("users");
        _assertOne(DashboardView.class);

        UI.getCurrent().navigate("payroll");
        _assertOne(PayrollRunsView.class);
        UI.getCurrent().navigate("payroll/" + run.getId());
        _assertOne(PayrollRunDetailView.class);
        if (payrollUseCase.getRun(hrCreated.user(), run.getId()).getStatus() == RunStatus.DRAFT) {
            _click(_get(Button.class, s -> s.withId("run-calculate")));
            assertEquals(RunStatus.CALCULATED, payrollUseCase.getRun(hrCreated.user(), run.getId()).getStatus());
        }

        // 5. Finance menyetujui dan menandai dibayar lewat detail run + melihat laporan
        _click(_get(Button.class, s -> s.withId("nav-logout")));
        loginViaUi(finUserName, "FinPass2026");
        _assertOne(DashboardView.class);
        UI.getCurrent().navigate("payroll/" + run.getId());
        _assertOne(PayrollRunDetailView.class);
        _click(_get(Button.class, s -> s.withId("run-ai-analyze")));
        _click(_get(Button.class, s -> s.withId("run-approve")));
        Dialog approveDialog = _get(Dialog.class);
        _click(_get(approveDialog, Button.class, s -> s.withText("Setujui payroll")));
        assertEquals(RunStatus.APPROVED, payrollUseCase.getRun(finCreated.user(), run.getId()).getStatus());

        UI.getCurrent().navigate("reports");
        _assertOne(ReportsView.class);

        payrollUseCase.markPaid(finCreated.user(), run.getId(), payrollUseCase.getRun(finCreated.user(), run.getId()).getVersion(), LocalDate.now(clock));

        // 6. Karyawan masuk -> melihat Slip Saya & dialog slip, diblokir dari /employees
        _click(_get(Button.class, s -> s.withId("nav-logout")));
        loginViaUi(empAccount, "EmpPass2026");
        _assertOne(DashboardView.class);
        UI.getCurrent().navigate("employees");
        _assertOne(DashboardView.class);
        UI.getCurrent().navigate("my-payslips");
        _assertOne(PayslipsView.class);
        _click(_get(Button.class, s -> s.withText("Buka & Cetak Slip")));
        _assertOne(PayslipDialog.class);
        _click(_get(Button.class, s -> s.withId("payslip-ai-explain")));
        _click(_get(Button.class, s -> s.withId("payslip-ai-diff")));
    }
}
