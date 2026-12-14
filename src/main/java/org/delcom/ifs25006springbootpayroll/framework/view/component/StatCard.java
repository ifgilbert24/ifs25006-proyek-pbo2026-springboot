package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/**
 * Kartu ringkasan angka metrik dengan tipografi tabular.
 */
public class StatCard extends Div {

    public StatCard(String label, String value, String hint) {
        addClassName("pr-stat-card");
        Span lbl = new Span(label);
        lbl.addClassName("pr-stat-label");
        Span val = new Span(value);
        val.addClassName("pr-stat-value");
        add(lbl, val);
        if (hint != null && !hint.isBlank()) {
            Span h = new Span(hint);
            h.addClassName("pr-small");
            add(h);
        }
    }
}
