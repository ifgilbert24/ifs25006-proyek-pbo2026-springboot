package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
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
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.AiPanel;
import org.delcom.ifs25006springbootpayroll.framework.view.component.Avatar;
import org.delcom.ifs25006springbootpayroll.framework.view.component.CommandPalette;
import org.delcom.ifs25006springbootpayroll.framework.view.component.StatusBadge;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ThemeToggle;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AiAdminUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AiSupport;
import org.delcom.ifs25006springbootpayroll.usecase.CopilotUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;

import java.time.Clock;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tata letak utama aplikasi berbasis AppLayout dengan sidebar ikon, Command Palette, chip periode, dan panel Copilot AI.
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
            Map.entry("ai-status", Set.of(Role.ADMIN)),
            Map.entry("rules", Set.of(Role.ADMIN, Role.HR, Role.FINANCE)),
            Map.entry("audit", Set.of(Role.ADMIN, Role.FINANCE))
    );

    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final AppConfig.AppSettings appSettings;
    private final PayrollPresenter presenter;
    private final PayrollUseCase payrollUseCase;
    private final Clock clock;

    private final Map<String, RouterLink> navLinks = new LinkedHashMap<>();
    private final Map<String, RouterLink> mobileLinks = new LinkedHashMap<>();
    private final Div drawerContainer = new Div();
    private final Div periodChip = new Div();
    private final Div avatarSlot = new Div();
    private final Span userBadge = new Span();
    private final Nav mobileNav = new Nav();
    private final CommandPalette commandPalette;
    private final AiPanel aiPanel;
    private Role builtForRole;
    private User activeUser;

    public MainLayout(
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            AppConfig.AppSettings appSettings,
            PayrollPresenter presenter,
            EmployeeUseCase employeeUseCase,
            PayrollUseCase payrollUseCase,
            CopilotUseCase copilotUseCase,
            AiAdminUseCase aiAdminUseCase,
            AiSupport aiSupport,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.appSettings = appSettings;
        this.presenter = presenter;
        this.payrollUseCase = payrollUseCase;
        this.clock = clock;
        this.commandPalette = new CommandPalette(employeeUseCase, payrollUseCase, presenter);
        this.aiPanel = new AiPanel(copilotUseCase, aiAdminUseCase, aiSupport);

        setPrimarySection(Section.DRAWER);

        Anchor skipLink = new Anchor("#main-content", "Lewati ke konten");
        skipLink.addClassName("pr-skip-link");
        skipLink.getElement().setAttribute("router-ignore", "true");

        DrawerToggle toggle = new DrawerToggle();
        toggle.setAriaLabel("Buka atau tutup menu navigasi");

        Span brandMark = new Span("PG");
        brandMark.addClassName("pr-auth-mark");
        brandMark.getStyle().set("width", "1.9rem").set("height", "1.9rem").set("font-size", "0.85rem");
        brandMark.getElement().setAttribute("aria-hidden", "true");

        Span appTitle = new Span("Sistem Penggajian");
        appTitle.addClassName("pr-brand-title");

        Span companyPill = new Span(appSettings.companyName());
        companyPill.addClassName("pr-company-pill");

        Div leftBrand = new Div(skipLink, toggle, brandMark, appTitle, companyPill);
        leftBrand.addClassName("pr-brand-wrap");

        periodChip.addClassName("pr-period-chip");
        periodChip.setVisible(false);

        Button searchBtn = new Button(compactNavButtonContent(VaadinIcon.SEARCH, "Cari"), e -> {
            if (activeUser != null) {
                commandPalette.openFor(activeUser);
            }
        });
        searchBtn.setId("cmd-palette-btn");
        searchBtn.setAriaLabel("Cari cepat (Ctrl+K)");
        searchBtn.getElement().setAttribute("title", "Cari cepat (Ctrl+K)");
        searchBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
        searchBtn.addClickShortcut(Key.KEY_K, KeyModifier.CONTROL);

        Button copilotBtn = new Button("Asisten AI", VaadinIcon.MAGIC.create(), e -> aiPanel.toggle());
        copilotBtn.setId("ai-copilot-toggle");
        copilotBtn.setAriaLabel("Asisten AI Copilot");
        copilotBtn.getElement().setAttribute("title", "Buka atau tutup panel Asisten AI");
        copilotBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);

        avatarSlot.addClassName("pr-avatar-wrap");

        userBadge.addClassName("pr-small");
        userBadge.addClassName("pr-user-label");

        Button logoutBtn = new Button(compactNavButtonContent(VaadinIcon.SIGN_OUT, "Keluar"), e -> {
            AuthSession.logout(appSettings);
            getUI().ifPresent(ui -> ui.navigate("login"));
        });
        logoutBtn.setId("nav-logout");
        logoutBtn.setAriaLabel("Keluar");
        logoutBtn.getElement().setAttribute("title", "Keluar dari sesi");
        logoutBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);

        ThemeToggle themeToggle = new ThemeToggle();

        HorizontalLayout userActions = new HorizontalLayout(periodChip, searchBtn, copilotBtn, avatarSlot, userBadge, themeToggle, logoutBtn);
        userActions.addClassName("pr-navbar-actions");
        userActions.setAlignItems(FlexComponent.Alignment.CENTER);
        userActions.setSpacing(false);

        HorizontalLayout navbar = new HorizontalLayout(leftBrand, userActions);
        navbar.addClassName("pr-navbar");
        navbar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        navbar.setAlignItems(FlexComponent.Alignment.CENTER);
        navbar.setWidthFull();
        navbar.getElement().setAttribute("role", "banner");
        addToNavbar(navbar);
        addToNavbar(false, aiPanel);

        Button collapseBtn = new Button("Ciutkan Menu", VaadinIcon.ANGLE_DOUBLE_LEFT.create());
        collapseBtn.setId("sidebar-collapse-toggle");
        collapseBtn.setAriaLabel("Ciutkan Menu navigasi");
        collapseBtn.getElement().setAttribute("title", "Ciutkan atau lebarkan sidebar");
        collapseBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
        collapseBtn.setWidthFull();
        collapseBtn.addClickListener(e -> getElement().executeJs(
                "const cls = 'pr-sidebar-collapsed';"
                        + "const on = document.documentElement.classList.toggle(cls);"
                        + "try { localStorage.setItem('pr-sidebar', on ? 'collapsed' : 'expanded'); } catch (err) {}"
        ));

        Span drawerCompany = new Span(appSettings.companyName());
        drawerCompany.addClassName("pr-drawer-company");

        drawerContainer.addClassName("pr-drawer-content");
        Div drawerTop = new Div(drawerCompany, drawerContainer);
        Div drawerFooter = new Div(collapseBtn);
        drawerFooter.addClassName("pr-drawer-footer");

        Div drawerShell = new Div(drawerTop, drawerFooter);
        drawerShell.addClassName("pr-drawer-shell");

        Nav drawerNav = new Nav();
        drawerNav.addClassName("pr-drawer-nav");
        drawerNav.setAriaLabel("Navigasi utama");
        drawerNav.add(drawerShell);
        addToDrawer(drawerNav);

        mobileNav.addClassName("pr-bottom-nav");
        mobileNav.setAriaLabel("Navigasi seluler");
        mobileNav.setVisible(false);
        addToNavbar(true, mobileNav);

        addAttachListener(e -> getElement().executeJs(
                "try { if (localStorage.getItem('pr-sidebar') === 'collapsed') "
                        + "document.documentElement.classList.add('pr-sidebar-collapsed'); } catch (err) {}"
        ));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<User> current = AuthSession.currentUser(userRepository, tokenSigner);
        if (current.isEmpty()) {
            event.rerouteTo("login");
            return;
        }
        User user = current.get();
        this.activeUser = user;
        rebuildNavigationIfNeeded(user);
        refreshPeriodChip(user);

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
        aiPanel.setContext(activeUser, currentPath, extractRunId(currentPath));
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

    private void refreshPeriodChip(User user) {
        periodChip.removeAll();
        if (!user.getRole().can(Permission.VIEW_PAYROLL_RESULTS)) {
            periodChip.setVisible(false);
            return;
        }
        List<PayrollRun> runs = payrollUseCase.listRuns(user);
        YearMonth now = YearMonth.now(clock);
        if (runs.isEmpty()) {
            periodChip.add(new Span("Periode " + presenter.periodLabel(now.getYear(), now.getMonthValue())));
        } else {
            PayrollRun latest = runs.getFirst();
            periodChip.add(
                    new Span(presenter.periodLabel(latest.getPeriodYear(), latest.getPeriodMonth())),
                    StatusBadge.forRun(latest.getStatus())
            );
        }
        periodChip.setVisible(true);
    }

    private void rebuildNavigationIfNeeded(User user) {
        userBadge.setText(user.getFullName() + " (" + presenter.roleLabel(user.getRole()) + ")");
        avatarSlot.removeAll();
        avatarSlot.add(new Avatar(user.getFullName()));
        if (builtForRole == user.getRole()) {
            return;
        }
        builtForRole = user.getRole();
        drawerContainer.removeAll();
        navLinks.clear();
        mobileNav.removeAll();
        mobileLinks.clear();

        Role role = user.getRole();

        addNavGroup("Beranda", Map.of("", "Beranda"));

        if (role == Role.HR) {
            Map<String, String> empMenu = new LinkedHashMap<>();
            empMenu.put("employees", "Karyawan");
            empMenu.put("departments", "Departemen");
            addNavGroup("Karyawan", empMenu);
        }

        if (role == Role.HR || role == Role.FINANCE) {
            Map<String, String> payrollMenu = new LinkedHashMap<>();
            if (role == Role.HR) {
                payrollMenu.put("attendance", "Absensi");
                payrollMenu.put("adjustments", "Penyesuaian");
            }
            payrollMenu.put("payroll", "Run Payroll");
            payrollMenu.put("reports", "Laporan");
            addNavGroup("Payroll", payrollMenu);
        }

        Map<String, String> accountMenu = new LinkedHashMap<>();
        accountMenu.put("my-payslips", "Slip Saya");
        accountMenu.put("profile", "Profil");
        addNavGroup("Akun", accountMenu);

        if (role == Role.ADMIN || role == Role.HR || role == Role.FINANCE) {
            Map<String, String> adminMenu = new LinkedHashMap<>();
            if (role == Role.ADMIN) {
                adminMenu.put("users", "Pengguna");
                adminMenu.put("ai-status", "Status AI");
            }
            adminMenu.put("rules", "Aturan");
            if (role == Role.ADMIN || role == Role.FINANCE) {
                adminMenu.put("audit", "Audit Log");
            }
            addNavGroup("Admin", adminMenu);
        }

        boolean isEmployeeOnly = role == Role.EMPLOYEE;
        mobileNav.setVisible(isEmployeeOnly);
        if (isEmployeeOnly) {
            addMobileLink("", "Beranda");
            addMobileLink("my-payslips", "Slip Saya");
            addMobileLink("profile", "Profil");
        }
    }

    private void addNavGroup(String title, Map<String, String> items) {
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
        Icon icon = iconFor(route).create();
        icon.setSize("16px");
        icon.getElement().setAttribute("aria-hidden", "true");
        Span text = new Span(label);
        text.addClassName("pr-nav-label");
        link.add(icon, text);
        link.setRoute(routeClassFor(route));
        link.getElement().setAttribute("title", label);
        return link;
    }

    private static Component compactNavButtonContent(VaadinIcon vaadinIcon, String label) {
        Icon icon = vaadinIcon.create();
        icon.setSize("16px");
        icon.getElement().setAttribute("aria-hidden", "true");
        Span text = new Span(label);
        text.addClassName("pr-hide-xs");
        Span wrap = new Span(icon, text);
        wrap.getStyle().set("display", "inline-flex").set("align-items", "center").set("gap", "0.35rem");
        return wrap;
    }

    private static VaadinIcon iconFor(String route) {
        return switch (route) {
            case "" -> VaadinIcon.DASHBOARD;
            case "employees" -> VaadinIcon.USERS;
            case "departments" -> VaadinIcon.BUILDING;
            case "attendance" -> VaadinIcon.CALENDAR_CLOCK;
            case "adjustments" -> VaadinIcon.SLIDERS;
            case "payroll" -> VaadinIcon.CALC_BOOK;
            case "reports" -> VaadinIcon.BAR_CHART;
            case "my-payslips" -> VaadinIcon.FILE_TEXT_O;
            case "profile" -> VaadinIcon.USER_CARD;
            case "users" -> VaadinIcon.KEY;
            case "ai-status" -> VaadinIcon.COG;
            case "rules" -> VaadinIcon.SCALE;
            case "audit" -> VaadinIcon.RECORDS;
            default -> VaadinIcon.CIRCLE;
        };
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
            case "ai-status" -> AiStatusView.class;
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

    private static Integer extractRunId(String path) {
        if (path != null && path.startsWith("payroll/")) {
            try {
                return Integer.parseInt(path.substring("payroll/".length()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
