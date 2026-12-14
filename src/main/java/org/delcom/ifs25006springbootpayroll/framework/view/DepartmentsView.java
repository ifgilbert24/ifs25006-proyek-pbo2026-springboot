package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.framework.auth.AuthSession;
import org.delcom.ifs25006springbootpayroll.framework.view.component.ConfirmActionDialog;
import org.delcom.ifs25006springbootpayroll.framework.view.component.PageHeader;
import org.delcom.ifs25006springbootpayroll.framework.view.component.UiHelpers;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;

/**
 * Manajemen daftar departemen perusahaan untuk HR.
 */
@Route(value = "departments", layout = MainLayout.class)
@PageTitle("Departemen - Sistem Penggajian")
public class DepartmentsView extends VerticalLayout implements BeforeEnterObserver {

    private final DepartmentUseCase departmentUseCase;
    private final IUserRepository userRepository;
    private final TokenSigner tokenSigner;
    private final Grid<Department> grid = new Grid<>(Department.class, false);

    public DepartmentsView(
            DepartmentUseCase departmentUseCase,
            IUserRepository userRepository,
            TokenSigner tokenSigner
    ) {
        this.departmentUseCase = departmentUseCase;
        this.userRepository = userRepository;
        this.tokenSigner = tokenSigner;

        setPadding(false);
        setSpacing(true);
        setWidthFull();

        Button addBtn = new Button("Tambah Departemen", e -> openEditDialog(null));
        addBtn.setId("dept-add");
        addBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        add(new PageHeader("Departemen", "Kelola unit kerja perusahaan.", addBtn));

        grid.addColumn(Department::getName).setHeader("Nama Departemen").setAutoWidth(true).setFlexGrow(1);
        grid.addComponentColumn(dept -> {
            Button edit = new Button("Ubah", e -> openEditDialog(dept));
            edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
            Button del = new Button("Hapus", e -> confirmDelete(dept));
            del.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);
            return new HorizontalLayout(edit, del);
        }).setHeader("Aksi").setAutoWidth(true);
        grid.setAllRowsVisible(true);

        add(new PageCard(grid));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        refresh();
    }

    private void refresh() {
        grid.setItems(departmentUseCase.listAll());
    }

    private void openEditDialog(Department existing) {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(existing == null ? "Tambah Departemen" : "Ubah Departemen");
        TextField nameField = new TextField("Nama Departemen");
        nameField.setWidthFull();
        if (existing != null) {
            nameField.setValue(existing.getName());
        }
        dialog.add(nameField);

        Button cancel = new Button("Batal", e -> dialog.close());
        Button save = new Button("Simpan", e -> {
            try {
                if (existing == null) {
                    departmentUseCase.create(actor, nameField.getValue());
                    UiHelpers.notifySuccess("Departemen ditambahkan.");
                } else {
                    departmentUseCase.update(actor, existing.getId(), nameField.getValue());
                    UiHelpers.notifySuccess("Departemen diperbarui.");
                }
                dialog.close();
                refresh();
            } catch (DomainException ex) {
                UiHelpers.notifyError(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void confirmDelete(Department dept) {
        User actor = AuthSession.currentUser(userRepository, tokenSigner).orElse(null);
        if (actor == null) {
            return;
        }
        new ConfirmActionDialog(
                "Hapus Departemen",
                "Yakin menghapus departemen " + dept.getName() + "? Departemen dengan karyawan aktif atau historis tidak dapat dihapus.",
                "Hapus",
                true,
                null,
                () -> {
                    try {
                        departmentUseCase.delete(actor, dept.getId());
                        UiHelpers.notifySuccess("Departemen dihapus.");
                        refresh();
                    } catch (DomainException ex) {
                        UiHelpers.notifyError(ex.getMessage());
                    }
                }
        ).open();
    }
}
