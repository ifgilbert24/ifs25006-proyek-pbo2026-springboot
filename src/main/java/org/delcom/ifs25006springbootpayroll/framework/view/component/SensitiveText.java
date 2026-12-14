package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Menampilkan nilai sensitif tersamar secara bawaan dan menyamarkannya kembali otomatis setelah 30 detik.
 */
public class SensitiveText extends HorizontalLayout {

    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sensitive-remask");
        t.setDaemon(true);
        return t;
    });

    private final Span valueSpan = new Span();
    private final Button toggleBtn = new Button("Tampilkan");
    private final String maskedText;
    private boolean revealed;
    private ScheduledFuture<?> pendingHide;

    public SensitiveText(String label, String maskedText, Supplier<String> revealAction) {
        this.maskedText = (maskedText == null || maskedText.isBlank()) ? "-" : maskedText;
        setAlignItems(Alignment.CENTER);
        setSpacing(true);

        Span lbl = new Span(label + ":");
        lbl.addClassName("pr-small");

        valueSpan.addClassName("pr-num");
        applyMasked();

        if (revealAction != null && !"-".equals(this.maskedText)) {
            toggleBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            toggleBtn.addClickListener(e -> {
                if (revealed) {
                    applyMasked();
                } else {
                    String plain = revealAction.get();
                    applyRevealed(plain);
                }
            });
            add(lbl, valueSpan, toggleBtn);
        } else {
            add(lbl, valueSpan);
        }

        addDetachListener(e -> cancelTimer());
    }

    private void applyMasked() {
        cancelTimer();
        revealed = false;
        valueSpan.setText(maskedText);
        valueSpan.getElement().setAttribute("aria-label", "Nilai disembunyikan");
        toggleBtn.setText("Tampilkan");
    }

    private void applyRevealed(String plain) {
        revealed = true;
        valueSpan.setText(plain == null || plain.isBlank() ? "-" : plain);
        valueSpan.getElement().removeAttribute("aria-label");
        toggleBtn.setText("Sembunyikan");

        UI ui = UI.getCurrent();
        if (ui != null) {
            cancelTimer();
            pendingHide = TIMER.schedule(() -> ui.access(this::applyMasked), 30, TimeUnit.SECONDS);
        }
    }

    private void cancelTimer() {
        if (pendingHide != null) {
            pendingHide.cancel(false);
            pendingHide = null;
        }
    }
}
