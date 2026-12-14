package org.delcom.ifs25006springbootpayroll.framework.view;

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
 * Halaman 404 ketika rute yang diminta tidak ditemukan.
 */
@PageTitle("Halaman Tidak Ditemukan - Sistem Penggajian")
public class RouteNotFoundView extends VerticalLayout implements HasErrorParameter<NotFoundException> {

    public RouteNotFoundView() {
        addClassName("pr-main-content");
        setAlignItems(Alignment.CENTER);
        setPadding(true);
        PageCard card = new PageCard(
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
