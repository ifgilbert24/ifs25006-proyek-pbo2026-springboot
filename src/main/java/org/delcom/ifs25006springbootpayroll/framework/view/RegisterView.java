package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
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
 * Halaman pendaftaran akun karyawan mandiri dua kolom dengan indikator kekuatan kata sandi.
 */
@Route("register")
@PageTitle("Daftar - Sistem Penggajian")
public class RegisterView extends Div implements BeforeEnterObserver {

    private final AuthUseCase authUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final AppConfig.AppSettings appSettings;

    private final TextField fullNameField = new TextField("Nama Lengkap");
    private final TextField usernameField = new TextField("Username");
    private final PasswordField passwordField = new PasswordField("Kata Sandi");
    private final Div pwdFill = new Div();
    private final Span pwdLabel = new Span("Kekuatan: belum diisi");
    private final Button submitBtn = new Button("Daftar");
    private final Paragraph errorBanner = new Paragraph();

    public RegisterView(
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

        Div hero = LoginView.buildAuthHero(
                appSettings.companyName(),
                "Akses slip gaji dan ringkasan pajak Anda dengan aman.",
                "Buat akun karyawan mandiri untuk melihat slip bulanan dan ringkasan penghasilan tahunan."
        );

        Div card = new Div();
        card.addClassName("pr-login-card");

        Span brandMark = new Span("PG");
        brandMark.addClassName("pr-auth-mark");
        brandMark.getElement().setAttribute("aria-hidden", "true");

        H1 title = new H1("Daftar Akun");
        Div brandRow = new Div(brandMark, title);
        brandRow.addClassName("pr-auth-brand");

        Paragraph company = new Paragraph(appSettings.companyName());
        company.addClassName("pr-small");

        fullNameField.setId("register-fullname");
        fullNameField.setWidthFull();
        fullNameField.setRequired(true);
        fullNameField.getElement().setAttribute("autocomplete", "name");
        UiHelpers.setInnerInputId(fullNameField, "register-fullname-input");

        usernameField.setId("register-username");
        usernameField.setWidthFull();
        usernameField.setRequired(true);
        usernameField.getElement().setAttribute("autocomplete", "username");
        UiHelpers.setInnerInputId(usernameField, "register-username-input");

        passwordField.setId("register-password");
        passwordField.setWidthFull();
        passwordField.setRequired(true);
        passwordField.setHelperText("Minimal 8 karakter, berisi huruf dan angka.");
        passwordField.setRevealButtonVisible(true);
        passwordField.setValueChangeMode(ValueChangeMode.EAGER);
        passwordField.getElement().setAttribute("autocomplete", "new-password");
        UiHelpers.setInnerInputId(passwordField, "register-password-input");

        pwdFill.addClassName("pr-pwd-fill");
        pwdFill.setWidth("0%");
        Div pwdBar = new Div(pwdFill);
        pwdBar.addClassName("pr-pwd-bar");
        Div pwdMeter = new Div(pwdBar, pwdLabel);
        pwdMeter.addClassName("pr-pwd-meter");
        pwdMeter.setWidthFull();
        passwordField.addValueChangeListener(e -> updatePasswordStrength(e.getValue()));

        errorBanner.addClassName("pr-banner");
        errorBanner.addClassName("pr-banner-error");
        errorBanner.getElement().setAttribute("role", "alert");
        errorBanner.setVisible(false);

        submitBtn.setId("register-submit");
        submitBtn.setWidthFull();
        submitBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submitBtn.addClickShortcut(Key.ENTER);
        submitBtn.addClickListener(e -> handleRegister());

        RouterLink loginLink = new RouterLink("Sudah punya akun? Masuk", LoginView.class);
        loginLink.setId("register-login-link");

        VerticalLayout form = new VerticalLayout(
                brandRow,
                company,
                errorBanner,
                fullNameField,
                usernameField,
                passwordField,
                pwdMeter,
                submitBtn,
                loginLink
        );
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        card.add(form);

        Div grid = new Div(hero, card);
        grid.addClassName("pr-auth-grid");
        add(grid);
    }

    private void updatePasswordStrength(String value) {
        String pwd = value == null ? "" : value;
        if (pwd.isEmpty()) {
            pwdFill.setWidth("0%");
            pwdLabel.setText("Kekuatan: belum diisi");
            return;
        }
        int score = 0;
        if (pwd.length() >= 8) {
            score++;
        }
        if (pwd.chars().anyMatch(Character::isLetter) && pwd.chars().anyMatch(Character::isDigit)) {
            score++;
        }
        if (pwd.length() >= 12 || pwd.chars().anyMatch(c -> !Character.isLetterOrDigit(c))) {
            score++;
        }
        switch (score) {
            case 0, 1 -> {
                pwdFill.setWidth("33%");
                pwdFill.getStyle().set("background-color", "var(--pr-danger-fg)");
                pwdLabel.setText("Kekuatan: Lemah");
            }
            case 2 -> {
                pwdFill.setWidth("68%");
                pwdFill.getStyle().set("background-color", "var(--pr-status-calc-fg)");
                pwdLabel.setText("Kekuatan: Cukup");
            }
            default -> {
                pwdFill.setWidth("100%");
                pwdFill.getStyle().set("background-color", "var(--pr-status-paid-fg)");
                pwdLabel.setText("Kekuatan: Kuat");
            }
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (AuthSession.currentUser(userRepository, tokenSigner).isPresent()) {
            event.forwardTo("");
        }
    }

    private void handleRegister() {
        submitBtn.setEnabled(false);
        errorBanner.setVisible(false);
        try {
            User user = authUseCase.registerEmployee(
                    usernameField.getValue(),
                    fullNameField.getValue(),
                    passwordField.getValue()
            );
            AuthSession.login(user, tokenSigner, appSettings);
            getUI().ifPresent(ui -> ui.navigate(""));
        } catch (DomainException ex) {
            errorBanner.setText(ex.getMessage());
            errorBanner.setVisible(true);
            submitBtn.setEnabled(true);
        }
    }
}
