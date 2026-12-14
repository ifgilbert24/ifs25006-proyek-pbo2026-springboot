package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.UploadHandler;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.adapter.storage.FileStorage;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;

/**
 * Halaman profil pengguna, unggah foto profil, dan penggantian kata sandi.
 */
@Route(value = "profile", layout = MainLayout.class)
@PageTitle("Profil Saya - Sistem Penggajian")
public class ProfileView extends VerticalLayout implements BeforeEnterObserver {

    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final UserAdminUseCase userAdminUseCase;
    private final FileStorage fileStorage;

    private final Div forcedBanner = new Div();
    private final TextField fullNameField = new TextField("Nama Lengkap");
    private final PasswordField currentPassField = new PasswordField("Kata Sandi Saat Ini");
    private final PasswordField newPassField = new PasswordField("Kata Sandi Baru");
    private final Paragraph strengthHint = new Paragraph("Minimal 8 karakter serta memuat huruf dan angka.");
    private final Image avatarPreview = new Image();
    private User currentUser;

    public ProfileView(
            IUserRepository userRepository,
            TokenSigner tokenSigner,
            UserAdminUseCase userAdminUseCase,
            FileStorage fileStorage
    ) {
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;
        this.userAdminUseCase = userAdminUseCase;
        this.fileStorage = fileStorage;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        add(new PageHeader("Profil Saya", "Kelola nama tampilan, foto profil, dan keamanan kata sandi."));

        forcedBanner.setWidthFull();
        forcedBanner.addClassName("pr-banner");
        forcedBanner.addClassName("pr-banner-warn");
        forcedBanner.setText("Anda login menggunakan kata sandi sementara. Ganti kata sandi Anda sebelum membuka menu lain.");
        forcedBanner.setVisible(false);
        add(forcedBanner);

        avatarPreview.setWidth("72px");
        avatarPreview.setHeight("72px");
        avatarPreview.setAlt("Foto profil pengguna");
        avatarPreview.getStyle().set("border-radius", "50%").set("object-fit", "cover");
        avatarPreview.setVisible(false);

        Upload upload = new Upload(UploadHandler.inMemory((meta, bytes) -> handlePhotoUpload(meta.fileName(), bytes)));
        upload.setAcceptedFileTypes("image/png", "image/jpeg");
        upload.setMaxFiles(1);
        upload.setMaxFileSize(FileStorage.MAX_BYTES);

        fullNameField.setWidthFull();
        currentPassField.setId("password-current");
        currentPassField.setWidthFull();
        UiHelpers.setInnerInputId(currentPassField, "password-current-input");

        newPassField.setId("password-new");
        newPassField.setWidthFull();
        newPassField.addValueChangeListener(e -> updateStrength(e.getValue()));
        UiHelpers.setInnerInputId(newPassField, "password-new-input");

        strengthHint.addClassName("pr-small");

        Button saveBtn = new Button("Simpan Perubahan", e -> saveProfile());
        saveBtn.setId("password-save");
        saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        PageCard photoCard = new PageCard(new H2("Foto Profil"), avatarPreview, upload);
        PageCard formCard = new PageCard(
                new H2("Data & Kata Sandi"),
                fullNameField,
                currentPassField,
                newPassField,
                strengthHint,
                saveBtn
        );
        formCard.setMaxWidth("560px");
        photoCard.setMaxWidth("560px");
        add(photoCard, formCard);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        currentUser = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (currentUser == null) {
            return;
        }
        forcedBanner.setVisible(currentUser.isMustChangePassword());
        fullNameField.setValue(currentUser.getFullName());
        if (currentUser.getPhotoPath() != null && !currentUser.getPhotoPath().isBlank()) {
            avatarPreview.setSrc("/uploads/" + currentUser.getPhotoPath());
            avatarPreview.setVisible(true);
        } else {
            avatarPreview.setVisible(false);
        }
    }

    private void handlePhotoUpload(String fileName, byte[] bytes) {
        if (currentUser == null) {
            return;
        }
        try {
            String savedName = fileStorage.save(fileName, bytes);
            currentUser = userAdminUseCase.updatePhoto(currentUser.getId(), savedName);
            getUI().ifPresent(ui -> ui.access(() -> {
                avatarPreview.setSrc("/uploads/" + savedName);
                avatarPreview.setVisible(true);
                UiHelpers.notifySuccess("Foto profil berhasil diperbarui.");
            }));
        } catch (DomainException ex) {
            getUI().ifPresent(ui -> ui.access(() -> UiHelpers.notifyError(ex.getMessage())));
        }
    }

    private void updateStrength(String value) {
        if (value == null || value.isEmpty()) {
            strengthHint.setText("Minimal 8 karakter serta memuat huruf dan angka.");
            return;
        }
        boolean hasLetter = value.chars().anyMatch(Character::isLetter);
        boolean hasDigit = value.chars().anyMatch(Character::isDigit);
        if (value.length() >= 8 && hasLetter && hasDigit) {
            strengthHint.setText("Kekuatan kata sandi: Kuat (memenuhi syarat).");
        } else {
            strengthHint.setText("Belum memenuhi syarat: minimal 8 karakter dengan huruf dan angka.");
        }
    }

    private void saveProfile() {
        if (currentUser == null) {
            return;
        }
        try {
            boolean changingPass = newPassField.getValue() != null && !newPassField.getValue().isEmpty();
            if (currentUser.isMustChangePassword() && !changingPass) {
                UiHelpers.notifyError("Masukkan kata sandi baru untuk mengganti kata sandi sementara.");
                return;
            }
            currentUser = userAdminUseCase.updateProfile(
                    currentUser.getId(),
                    fullNameField.getValue(),
                    currentPassField.getValue(),
                    newPassField.getValue()
            );
            currentPassField.clear();
            newPassField.clear();
            forcedBanner.setVisible(false);
            UiHelpers.notifySuccess("Profil berhasil disimpan.");
        } catch (DomainException ex) {
            UiHelpers.notifyError(ex.getMessage());
        }
    }
}
