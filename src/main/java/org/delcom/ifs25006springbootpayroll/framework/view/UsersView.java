package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ConfirmActionDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;

/**
 * Manajemen akun pengguna dan peran oleh Admin sistem.
 */
@Route(value = "users", layout = MainLayout.class)
@PageTitle("Pengguna - Sistem Penggajian")
public class UsersView extends VerticalLayout implements BeforeEnterObserver {

    private final UserAdminUseCase userAdminUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final PayrollPresenter presenter;
    private final Grid<User> grid = new Grid<>(User.class, false);

    public UsersView(
            UserAdminUseCase userAdminUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            PayrollPresenter presenter
    ) {
        this.userAdminUseCase = userAdminUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.presenter = presenter;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        Button addBtn = new Button("Tambah Pengguna", e -> openCreateDialog());
        addBtn.setId("user-add");
        addBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        add(new PageHeader("Pengguna", "Kelola akun Admin, HR, Finance, dan Karyawan.", addBtn));

        grid.addColumn(User::getUsername).setHeader("Username").setAutoWidth(true);
        grid.addColumn(User::getFullName).setHeader("Nama Lengkap").setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(u -> presenter.roleLabel(u.getRole())).setHeader("Peran").setAutoWidth(true);
        grid.addColumn(u -> u.isActive() ? "Aktif" : "Nonaktif").setHeader("Status").setAutoWidth(true);
        grid.addComponentColumn(u -> {
            Button edit = new Button("Ubah", e -> openEditDialog(u));
            edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
            Button reset = new Button("Reset Sandi", e -> confirmReset(u));
            reset.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            return new HorizontalLayout(edit, reset);
        }).setHeader("Aksi").setAutoWidth(true);
        grid.setAllRowsVisible(true);

        add(new PageCard(grid));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        refresh();
    }

    private void refresh() {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor != null && actor.getRole() == Role.ADMIN) {
            grid.setItems(userAdminUseCase.listAll(actor));
        }
    }

    private void openCreateDialog() {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Tambah Pengguna");
        TextField usernameField = new TextField("Username");
        TextField fullNameField = new TextField("Nama Lengkap");
        ComboBox<Role> roleBox = new ComboBox<>("Peran", Role.values());
        roleBox.setItemLabelGenerator(presenter::roleLabel);
        roleBox.setValue(Role.HR);
        dialog.add(new VerticalLayout(usernameField, fullNameField, roleBox));

        Button cancel = new Button("Batal", e -> dialog.close());
        Button save = new Button("Buat Akun", e -> {
            try {
                UserAdminUseCase.CreatedUser created = userAdminUseCase.create(
                        actor, usernameField.getValue(), fullNameField.getValue(), roleBox.getValue());
                dialog.close();
                refresh();
                showTemporaryPasswordDialog(created.user().getUsername(), created.temporaryPassword());
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void openEditDialog(User target) {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Ubah Pengguna: " + target.getUsername());
        TextField fullNameField = new TextField("Nama Lengkap", target.getFullName(), "");
        fullNameField.setValue(target.getFullName());
        ComboBox<Role> roleBox = new ComboBox<>("Peran", Role.values());
        roleBox.setItemLabelGenerator(presenter::roleLabel);
        roleBox.setValue(target.getRole());
        Checkbox activeCheck = new Checkbox("Akun aktif", target.isActive());
        dialog.add(new VerticalLayout(fullNameField, roleBox, activeCheck));

        Button cancel = new Button("Batal", e -> dialog.close());
        Button save = new Button("Simpan", e -> {
            try {
                userAdminUseCase.update(actor, target.getId(), fullNameField.getValue(),
                        roleBox.getValue(), Boolean.TRUE.equals(activeCheck.getValue()));
                dialog.close();
                refresh();
                UiHelpers.notifySuccess("Pengguna diperbarui.");
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void confirmReset(User target) {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        new ConfirmActionDialog(
                "Reset Kata Sandi",
                "Kata sandi baru sementara akan dibuat untuk " + target.getUsername() + " dan pengguna wajib menggantinya saat masuk.",
                "Reset Sandi",
                true,
                null,
                () -> {
                    try {
                        String temp = userAdminUseCase.resetPassword(actor, target.getId());
                        showTemporaryPasswordDialog(target.getUsername(), temp);
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                    }
                }
        ).open();
    }

    private void showTemporaryPasswordDialog(String username, String tempPassword) {
        Dialog info = new Dialog();
        info.setHeaderTitle("Kata Sandi Sementara");
        TextField passCopy = new TextField("Kata sandi sementara untuk " + username);
        passCopy.setValue(tempPassword);
        passCopy.setReadOnly(true);
        passCopy.setWidthFull();
        Paragraph warn = new Paragraph("Catat atau salin sekarang. Kata sandi ini hanya ditampilkan satu kali.");
        warn.addClassName("pr-small");
        Button copyBtn = new Button("Salin", e -> {
            getUI().ifPresent(ui -> ui.getPage().executeJs("navigator.clipboard?.writeText($0)", tempPassword));
            UiHelpers.notifySuccess("Disalin ke clipboard.");
        });
        Button closeBtn = new Button("Tutup", e -> info.close());
        closeBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        info.add(new VerticalLayout(warn, passCopy));
        info.getFooter().add(copyBtn, closeBtn);
        info.open();
    }
}
