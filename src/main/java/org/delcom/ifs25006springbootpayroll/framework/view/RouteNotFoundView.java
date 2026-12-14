package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasErrorParameter;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.PageTitle;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Halaman 404 dengan ilustrasi SVG ringan ketika rute yang diminta tidak ditemukan.
 */
@PageTitle("Halaman Tidak Ditemukan - Sistem Penggajian")
public class RouteNotFoundView extends VerticalLayout implements HasErrorParameter<NotFoundException> {

    private static final String NOT_FOUND_SVG = """
            <svg width="96" height="72" viewBox="0 0 96 72" fill="none" aria-hidden="true">
              <rect x="8" y="10" width="80" height="52" rx="12" fill="var(--pr-primary-soft)" stroke="var(--pr-primary)" stroke-width="2"/>
              <path d="M26 28H70M26 38H54M26 48H42" stroke="var(--pr-primary)" stroke-width="2.5" stroke-linecap="round"/>
              <circle cx="72" cy="46" r="10" fill="var(--pr-surface)" stroke="var(--pr-accent)" stroke-width="2.5"/>
              <path d="M79 53L85 59" stroke="var(--pr-accent)" stroke-width="2.5" stroke-linecap="round"/>
            </svg>
            """;

    public RouteNotFoundView() {
        addClassName("pr-main-content");
        setAlignItems(Alignment.CENTER);
        setPadding(true);
        PageCard card = new PageCard(
                new Html(NOT_FOUND_SVG),
                new H1("404 - Halaman tidak ditemukan"),
                new Paragraph("Halaman yang Anda cari tidak tersedia atau telah dipindahkan."),
                createHomeButton()
        );
        card.setMaxWidth("520px");
        add(card);
    }

    private Button createHomeButton() {
        Button home = new Button("Kembali ke Beranda", e -> getUI().ifPresent(ui -> ui.navigate("")));
        home.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        return home;
    }

    @Override
    public int setErrorParameter(BeforeEnterEvent event, ErrorParameter<NotFoundException> parameter) {
        return HttpServletResponse.SC_NOT_FOUND;
    }
}
