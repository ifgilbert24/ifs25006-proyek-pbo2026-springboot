package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Tombol pengubah tema terang dan gelap yang menyinkronkan preferensi ke localStorage.
 */
public class ThemeToggle extends Button {

    public ThemeToggle() {
        setId("theme-toggle");
        addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        setAriaLabel("Ubah tema terang atau gelap");
        setIcon(new Icon(VaadinIcon.ADJUST));
        getElement().setAttribute("title", "Ubah tema terang atau gelap");

        addAttachListener(e -> syncThemeOnAttach(this));
        addClickListener(e -> getElement().executeJs(
                "const root = document.documentElement;" +
                "const next = root.dataset.theme === 'dark' ? 'light' : 'dark';" +
                "root.dataset.theme = next;" +
                "try { localStorage.setItem('pr-theme', next); } catch (err) {}"
        ));
    }

    public static void syncThemeOnAttach(Component component) {
        component.getElement().executeJs(
                "let saved = null;" +
                "try { saved = localStorage.getItem('pr-theme'); } catch (err) {}" +
                "if (!saved && window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) { saved = 'dark'; }" +
                "document.documentElement.dataset.theme = saved === 'dark' ? 'dark' : 'light';"
        );
    }
}
