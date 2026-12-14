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
 * Halaman masuk pengguna dengan autentikasi berbasis kata sandi bersalt dan pesan gagal generik.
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

        Div card = new Div();
        card.addClassName("pr-login-card");

        Span brandMark = new Span("PG");
        brandMark.addClassName("pr-auth-mark");
        brandMark.getElement().setAttribute("aria-hidden", "true");

        H1 title = new H1("Sistem Penggajian");
        Div brandRow = new Div(brandMark, title);
        brandRow.addClassName("pr-auth-brand");

        Paragraph company = new Paragraph(appSettings.companyName());
        company.addClassName("pr-small");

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

        VerticalLayout form = new VerticalLayout(brandRow, company, errorBanner, usernameField, passwordField, submitBtn, registerLink);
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
