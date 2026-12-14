package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.RouterLink;

/**
 * Header halaman dengan breadcrumb opsional, judul utama, subjudul, dan tombol aksi di kanan.
 */
public class PageHeader extends Div {

    private final Div actions = new Div();

    public PageHeader(String title, String subtitle, Component... actionComponents) {
        addClassName("pr-page-header");
        setWidthFull();

        Div left = new Div();
        H1 h1 = new H1(title);
        left.add(h1);
        if (subtitle != null && !subtitle.isBlank()) {
            Paragraph sub = new Paragraph(subtitle);
            sub.addClassName("pr-small");
            sub.getStyle().set("margin", "0.25rem 0 0 0");
            left.add(sub);
        }

        actions.addClassName("pr-page-actions");
        if (actionComponents != null && actionComponents.length > 0) {
            actions.add(actionComponents);
        }
        add(left, actions);
    }

    public PageHeader withBreadcrumb(String parentLabel, Class<? extends Component> parentView, String currentLabel) {
        Div bc = new Div();
        bc.addClassName("pr-breadcrumb");
        RouterLink link = new RouterLink(parentLabel, parentView);
        bc.add(link, new Span("/"), new Span(currentLabel));
        getComponentAt(0).getElement().insertChild(0, bc.getElement());
        return this;
    }

    public Div getActions() {
        return actions;
    }
}
