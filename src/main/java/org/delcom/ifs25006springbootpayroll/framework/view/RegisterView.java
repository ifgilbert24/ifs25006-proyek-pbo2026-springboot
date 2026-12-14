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
 * Halaman pendaftaran akun karyawan mandiri pada rute publik /register.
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
        passwordField.getElement().setAttribute("autocomplete", "new-password");
        UiHelpers.setInnerInputId(passwordField, "register-password-input");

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
                submitBtn,
                loginLink
        );
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        card.add(form);
        add(card);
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
