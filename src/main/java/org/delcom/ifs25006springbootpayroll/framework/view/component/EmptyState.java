package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;

/**
 * Keadaan kosong dengan ilustrasi SVG geometris, judul, deskripsi, dan tombol aksi opsional.
 */
public class EmptyState extends Div {

    private static final String SVG_MARK = """
            <svg width="48" height="48" viewBox="0 0 48 48" fill="none" aria-hidden="true">
              <rect x="6" y="10" width="36" height="28" rx="6" fill="#EEF2FF" stroke="#4338CA" stroke-width="2"/>
              <path d="M14 20H34M14 26H28M14 32H22" stroke="#4338CA" stroke-width="2" stroke-linecap="round"/>
            </svg>
            """;

    public EmptyState(String title, String description, Component ctaButton) {
        addClassName("pr-empty");
        Html icon = new Html(SVG_MARK);
        H2 heading = new H2(title);
        Paragraph p = new Paragraph(description);
        p.addClassName("pr-small");
        add(icon, heading, p);
        if (ctaButton != null) {
            add(ctaButton);
        }
    }
}
