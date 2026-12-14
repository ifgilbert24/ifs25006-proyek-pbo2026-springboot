package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import java.io.ByteArrayInputStream;
import java.util.function.Supplier;

/**
 * Kumpulan utilitas UI Vaadin untuk notifikasi, ID elemen uji, dan unduhan CSV.
 */
public final class UiHelpers {

    private UiHelpers() {
    }

    public static void notifySuccess(String message) {
        Notification n = Notification.show(message, 3000, Notification.Position.TOP_END);
        n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
    }

    public static void notifyError(String message) {
        Notification n = Notification.show(message, 5000, Notification.Position.TOP_END);
        n.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }

    public static void setInnerInputId(HasElement field, String innerId) {
        field.getElement().executeJs(
                "const el = this; requestAnimationFrame(() => {"
                        + "const inp = el.querySelector('input, textarea');"
                        + "if (inp) inp.id = $0;"
                        + "});",
                innerId
        );
    }

    public static Anchor csvDownloadAnchor(String buttonText, String buttonId, String filename, Supplier<byte[]> csvSupplier) {
        DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
            byte[] bytes = csvSupplier.get();
            return new DownloadResponse(new ByteArrayInputStream(bytes), filename, "text/csv; charset=utf-8", bytes.length);
        });
        Anchor anchor = new Anchor(handler, "");
        anchor.getElement().setAttribute("download", filename);
        Button btn = new Button(buttonText);
        btn.setId(buttonId);
        btn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        anchor.add(btn);
        return anchor;
    }
}
