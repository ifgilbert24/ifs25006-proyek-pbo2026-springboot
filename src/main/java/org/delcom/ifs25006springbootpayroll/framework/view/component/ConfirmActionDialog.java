package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;

/**
 * Dialog konfirmasi aksi finansial atau destruktif dengan ringkasan dampak dan pemeriksaan opsional.
 */
public class ConfirmActionDialog extends Dialog {

    public ConfirmActionDialog(
            String title,
            String summary,
            String confirmText,
            boolean destructive,
            String checkLabel,
            Runnable onConfirm
    ) {
        setHeaderTitle(title);
        setCloseOnEsc(true);
        setCloseOnOutsideClick(false);

        Paragraph msg = new Paragraph(summary);
        msg.setMaxWidth("440px");
        add(msg);

        Button cancel = new Button("Batal", e -> close());
        Button confirm = new Button(confirmText);
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        if (destructive) {
            confirm.addThemeVariants(ButtonVariant.LUMO_ERROR);
        }

        if (checkLabel != null && !checkLabel.isBlank()) {
            Checkbox check = new Checkbox(checkLabel);
            confirm.setEnabled(false);
            check.addValueChangeListener(e -> confirm.setEnabled(Boolean.TRUE.equals(e.getValue())));
            add(check);
        }

        confirm.addClickListener(e -> {
            confirm.setEnabled(false);
            close();
            onConfirm.run();
        });

        getFooter().add(cancel, confirm);
    }
}
