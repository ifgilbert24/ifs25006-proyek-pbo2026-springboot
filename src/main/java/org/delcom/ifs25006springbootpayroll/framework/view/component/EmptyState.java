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
            <svg width="56" height="56" viewBox="0 0 56 56" fill="none" aria-hidden="true">
              <rect x="8" y="12" width="40" height="32" rx="8" fill="var(--pr-primary-soft)" stroke="var(--pr-primary)" stroke-width="2"/>
              <path d="M16 23H40M16 30H32M16 37H25" stroke="var(--pr-primary)" stroke-width="2" stroke-linecap="round"/>
            </svg>
            """;

    public EmptyState(String title, String description, Component ctaButton) {
        addClassName("pr-empty");
        setWidthFull();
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
