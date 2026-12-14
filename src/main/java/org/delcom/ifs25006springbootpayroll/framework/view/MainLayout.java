package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.RouterLink;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ThemeToggle;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tata letak utama aplikasi berbasis AppLayout dengan kontrol akses rute dan navigasi per peran.
 */
public class MainLayout extends AppLayout implements BeforeEnterObserver, AfterNavigationObserver {

    private static final Map<String, Set<Role>> ROUTE_ROLES = Map.ofEntries(
            Map.entry("", Set.of(Role.ADMIN, Role.HR, Role.FINANCE, Role.EMPLOYEE)),
            Map.entry("my-payslips", Set.of(Role.ADMIN, Role.HR, Role.FINANCE, Role.EMPLOYEE)),
            Map.entry("profile", Set.of(Role.ADMIN, Role.HR, Role.FINANCE, Role.EMPLOYEE)),
            Map.entry("employees", Set.of(Role.HR)),
            Map.entry("employees/new", Set.of(Role.HR)),
            Map.entry("departments", Set.of(Role.HR)),
            Map.entry("attendance", Set.of(Role.HR)),
            Map.entry("adjustments", Set.of(Role.HR)),
            Map.entry("payroll", Set.of(Role.HR, Role.FINANCE)),
            Map.entry("reports", Set.of(Role.HR, Role.FINANCE)),
            Map.entry("users", Set.of(Role.ADMIN)),
            Map.entry("rules", Set.of(Role.ADMIN, Role.HR, Role.FINANCE)),
            Map.entry("audit", Set.of(Role.ADMIN, Role.FINANCE))
    );

    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final AppConfig.AppSettings appSettings;
    private final PayrollPresenter presenter;

    private final Map<String, RouterLink> navLinks = new LinkedHashMap<>();
    private final Map<String, RouterLink> mobileLinks = new LinkedHashMap<>();
    private final Div drawerContainer = new Div();
    private final Span userBadge = new Span();
    private final Nav mobileNav = new Nav();
    private Role builtForRole;

    public MainLayout(
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            AppConfig.AppSettings appSettings,
            PayrollPresenter presenter
    ) {
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.appSettings = appSettings;
        this.presenter = presenter;

        setPrimarySection(Section.DRAWER);

        Anchor skipLink = new Anchor("#main-content", "Lewati ke konten");
        skipLink.addClassName("pr-skip-link");
        skipLink.getElement().setAttribute("router-ignore", "true");

        DrawerToggle toggle = new DrawerToggle();
        toggle.setAriaLabel("Buka atau tutup menu navigasi");

        Span appTitle = new Span("Sistem Penggajian");
        appTitle.addClassName("pr-brand-title");

        Span companyPill = new Span(appSettings.companyName());
        companyPill.addClassName("pr-company-pill");

        Div leftBrand = new Div(skipLink, toggle, appTitle, companyPill);
        leftBrand.addClassName("pr-brand-wrap");

        userBadge.addClassName("pr-small");
        Button logoutBtn = new Button("Keluar", e -> {
            AuthSession.logout(appSettings);
            getUI().ifPresent(ui -> ui.navigate("login"));
        });
        logoutBtn.setId("nav-logout");
        logoutBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);

        ThemeToggle themeToggle = new ThemeToggle();

        HorizontalLayout userActions = new HorizontalLayout(userBadge, themeToggle, logoutBtn);
        userActions.setAlignItems(FlexComponent.Alignment.CENTER);
        userActions.setSpacing(true);

        HorizontalLayout navbar = new HorizontalLayout(leftBrand, userActions);
        navbar.addClassName("pr-navbar");
        navbar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        navbar.setAlignItems(FlexComponent.Alignment.CENTER);
        navbar.setWidthFull();
        addToNavbar(navbar);

        drawerContainer.addClassName("pr-drawer-content");
        Nav drawerNav = new Nav();
        drawerNav.setAriaLabel("Navigasi utama");
        drawerNav.add(drawerContainer);
        addToDrawer(drawerNav);

        mobileNav.addClassName("pr-bottom-nav");
        mobileNav.setAriaLabel("Navigasi seluler");
        mobileNav.setVisible(false);
        addToNavbar(true, mobileNav);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<User> current = AuthSession.currentUser(userRepository, tokenSigner);
        if (current.isEmpty()) {
            event.rerouteTo("login");
            return;
        }
        User user = current.get();
        rebuildNavigationIfNeeded(user);

        String path = event.getLocation().getPath();
        if (user.isMustChangePassword() && !"profile".equals(path)) {
            UiHelpers.notifyError("Anda wajib mengganti kata sandi sementara sebelum melanjutkan.");
            event.rerouteTo("profile");
            return;
        }

        if (!isRouteAllowed(user.getRole(), path)) {
            UiHelpers.notifyError("Anda tidak memiliki akses ke halaman ini.");
            event.rerouteTo("");
        }
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        String currentPath = event.getLocation().getPath();
        updateActiveLinks(navLinks, currentPath);
        updateActiveLinks(mobileLinks, currentPath);
    }

    @Override
    public void showRouterLayoutContent(HasElement content) {
        super.showRouterLayoutContent(content);
        if (content != null) {
            content.getElement().setAttribute("id", "main-content");
            content.getElement().setAttribute("role", "main");
            content.getElement().setAttribute("tabindex", "-1");
            content.getElement().getClassList().add("pr-main-content");
            if (builtForRole == Role.EMPLOYEE) {
                content.getElement().getClassList().add("pr-has-bottom-nav");
            } else {
                content.getElement().getClassList().remove("pr-has-bottom-nav");
            }
        }
    }

    private void rebuildNavigationIfNeeded(User user) {
        userBadge.setText(user.getFullName() + " (" + presenter.roleLabel(user.getRole()) + ")");
        if (builtForRole == user.getRole()) {
            return;
        }
        builtForRole = user.getRole();
        drawerContainer.removeAll();
        navLinks.clear();
        mobileNav.removeAll();
        mobileLinks.clear();

        Role role = user.getRole();

        addNavGroup("Beranda", Map.of("", "Beranda"), role);

        if (role == Role.HR) {
            Map<String, String> empMenu = new LinkedHashMap<>();
            empMenu.put("employees", "Karyawan");
            empMenu.put("departments", "Departemen");
            addNavGroup("Karyawan", empMenu, role);
        }

        if (role == Role.HR || role == Role.FINANCE) {
            Map<String, String> payrollMenu = new LinkedHashMap<>();
            if (role == Role.HR) {
                payrollMenu.put("attendance", "Absensi");
                payrollMenu.put("adjustments", "Penyesuaian");
            }
            payrollMenu.put("payroll", "Run Payroll");
            payrollMenu.put("reports", "Laporan");
            addNavGroup("Payroll", payrollMenu, role);
        }

        Map<String, String> accountMenu = new LinkedHashMap<>();
        accountMenu.put("my-payslips", "Slip Saya");
        accountMenu.put("profile", "Profil");
        addNavGroup("Akun", accountMenu, role);

        if (role == Role.ADMIN || role == Role.HR || role == Role.FINANCE) {
            Map<String, String> adminMenu = new LinkedHashMap<>();
            if (role == Role.ADMIN) {
                adminMenu.put("users", "Pengguna");
            }
            adminMenu.put("rules", "Aturan");
            if (role == Role.ADMIN || role == Role.FINANCE) {
                adminMenu.put("audit", "Audit Log");
            }
            addNavGroup("Admin", adminMenu, role);
        }

        boolean isEmployeeOnly = role == Role.EMPLOYEE;
        mobileNav.setVisible(isEmployeeOnly);
        if (isEmployeeOnly) {
            addMobileLink("", "Beranda");
            addMobileLink("my-payslips", "Slip Saya");
            addMobileLink("profile", "Profil");
        }
    }

    private void addNavGroup(String title, Map<String, String> items, Role role) {
        H2 heading = new H2(title);
        heading.addClassName("pr-nav-group-title");
        drawerContainer.add(heading);
        for (Map.Entry<String, String> entry : items.entrySet()) {
            RouterLink link = createRouteLink(entry.getKey(), entry.getValue());
            link.addClassName("pr-nav-link");
            drawerContainer.add(link);
            navLinks.put(entry.getKey(), link);
        }
    }

    private void addMobileLink(String route, String label) {
        RouterLink link = createRouteLink(route, label);
        mobileNav.add(link);
        mobileLinks.put(route, link);
    }

    private RouterLink createRouteLink(String route, String label) {
        RouterLink link = new RouterLink();
        link.setText(label);
        link.setRoute(routeClassFor(route));
        return link;
    }

    private static Class<? extends Component> routeClassFor(String route) {
        return switch (route) {
            case "" -> DashboardView.class;
            case "employees" -> EmployeesView.class;
            case "departments" -> DepartmentsView.class;
            case "attendance" -> AttendanceView.class;
            case "adjustments" -> AdjustmentsView.class;
            case "payroll" -> PayrollRunsView.class;
            case "reports" -> ReportsView.class;
            case "my-payslips" -> PayslipsView.class;
            case "profile" -> ProfileView.class;
            case "users" -> UsersView.class;
            case "rules" -> RulesView.class;
            case "audit" -> AuditLogView.class;
            default -> DashboardView.class;
        };
    }

    private static boolean isRouteAllowed(Role role, String path) {
        String normalized = path == null ? "" : path;
        if (normalized.startsWith("employees/")) {
            return role == Role.HR;
        }
        if (normalized.startsWith("payroll/")) {
            return role == Role.HR || role == Role.FINANCE;
        }
        Set<Role> allowed = ROUTE_ROLES.get(normalized);
        return allowed != null && allowed.contains(role);
    }

    private static void updateActiveLinks(Map<String, RouterLink> links, String currentPath) {
        String normalized = currentPath == null ? "" : currentPath;
        for (Map.Entry<String, RouterLink> entry : links.entrySet()) {
            String key = entry.getKey();
            boolean active = key.isEmpty()
                    ? normalized.isEmpty()
                    : normalized.equals(key) || normalized.startsWith(key + "/");
            if (active) {
                entry.getValue().getElement().setAttribute("aria-current", "page");
            } else {
                entry.getValue().getElement().removeAttribute("aria-current");
            }
        }
    }
}
