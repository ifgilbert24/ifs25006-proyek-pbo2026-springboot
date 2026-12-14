package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.UnorderedList;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ThemeToggle;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;

/**
 * Halaman masuk pengguna dua kolom dengan panel hero merek dan autentikasi berbasis kata sandi bersalt.
 */
@Route("login")
@PageTitle("Masuk - Sistem Penggajian")
public class LoginView extends Div implements BeforeEnterObserver {

    private final AuthUseCase authUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final AppConfig.AppSettings appSettings;

    private final TextField usernameField = new TextField("Username");
    private final PasswordField passwordField = new PasswordField("Kata Sandi");
    private final Button submitBtn = new Button("Masuk");
    private final Paragraph errorBanner = new Paragraph();

    public LoginView(
            AuthUseCase authUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            AppConfig.AppSettings appSettings
    ) {
        this.authUseCase = authUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.appSettings = appSettings;

        addClassName("pr-login-shell");
        getElement().setAttribute("role", "main");
        addAttachListener(e -> ThemeToggle.syncThemeOnAttach(this));

        Div hero = buildAuthHero(
                appSettings.companyName(),
                "Penggajian modern yang rapi, terverifikasi, dan patuh regulasi Indonesia.",
                "Perhitungan PPh 21 TER, BPJS, lembur Kepnaker, dan persetujuan maker-checker dalam satu alur."
        );

        Div card = new Div();
        card.addClassName("pr-login-card");

        Span brandMark = new Span("PG");
        brandMark.addClassName("pr-auth-mark");
        brandMark.getElement().setAttribute("aria-hidden", "true");

        H1 title = new H1("Sistem Penggajian");
        Div brandRow = new Div(brandMark, title);
        brandRow.addClassName("pr-auth-brand");

        Paragraph subtitle = new Paragraph("Masuk untuk mengelola atau melihat slip gaji Anda.");
        subtitle.addClassName("pr-small");

        usernameField.setId("login-username");
        usernameField.setWidthFull();
        usernameField.setRequired(true);
        usernameField.getElement().setAttribute("autocomplete", "username");
        UiHelpers.setInnerInputId(usernameField, "login-username-input");

        passwordField.setId("login-password");
        passwordField.setWidthFull();
        passwordField.setRequired(true);
        passwordField.setRevealButtonVisible(true);
        passwordField.getElement().setAttribute("autocomplete", "current-password");
        UiHelpers.setInnerInputId(passwordField, "login-password-input");

        errorBanner.addClassName("pr-banner");
        errorBanner.addClassName("pr-banner-error");
        errorBanner.getElement().setAttribute("role", "alert");
        errorBanner.setVisible(false);

        submitBtn.setId("login-submit");
        submitBtn.setWidthFull();
        submitBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submitBtn.addClickShortcut(Key.ENTER);
        submitBtn.addClickListener(e -> handleLogin());

        RouterLink registerLink = new RouterLink("Daftar akun baru", RegisterView.class);
        registerLink.setId("login-register-link");

        VerticalLayout form = new VerticalLayout(brandRow, subtitle, errorBanner, usernameField, passwordField, submitBtn, registerLink);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        card.add(form);

        Div grid = new Div(hero, card);
        grid.addClassName("pr-auth-grid");
        add(grid);
    }

    static Div buildAuthHero(String companyName, String headline, String subline) {
        Div hero = new Div();
        hero.addClassName("pr-auth-hero");

        Span pill = new Span(companyName);
        pill.getStyle()
                .set("display", "inline-flex")
                .set("padding", "0.2rem 0.65rem")
                .set("border-radius", "999px")
                .set("background", "rgba(255,255,255,0.16)")
                .set("font-size", "0.8125rem")
                .set("font-weight", "600")
                .set("width", "fit-content");

        H2 heroTitle = new H2(headline);
        Paragraph heroSub = new Paragraph(subline);
        heroSub.addClassName("pr-auth-hero-sub");

        UnorderedList bullets = new UnorderedList(
                heroBullet("PPh 21 TER dan rekonsiliasi Desember deterministik"),
                heroBullet("Persetujuan maker-checker HR dan Keuangan"),
                heroBullet("Audit append-only serta asisten AI tanpa kebocoran PII")
        );
        bullets.addClassName("pr-auth-bullets");

        Div top = new Div(pill, heroTitle, heroSub);
        top.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.75rem");
        hero.add(top, bullets);
        return hero;
    }

    private static ListItem heroBullet(String text) {
        Icon check = VaadinIcon.CHECK_CIRCLE_O.create();
        check.setSize("16px");
        check.getElement().setAttribute("aria-hidden", "true");
        return new ListItem(check, new Span(text));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (AuthSession.currentUser(userRepository, tokenSigner).isPresent()) {
            event.forwardTo("");
        }
    }

    private void handleLogin() {
        submitBtn.setEnabled(false);
        errorBanner.setVisible(false);
        try {
            User user = authUseCase.login(usernameField.getValue(), passwordField.getValue());
            AuthSession.login(user, tokenSigner, appSettings);
            if (user.isMustChangePassword()) {
                getUI().ifPresent(ui -> ui.navigate("profile"));
            } else {
                getUI().ifPresent(ui -> ui.navigate(""));
            }
        } catch (DomainException ex) {
            errorBanner.setText(ex.getMessage());
            errorBanner.setVisible(true);
            submitBtn.setEnabled(true);
        }
    }
}
