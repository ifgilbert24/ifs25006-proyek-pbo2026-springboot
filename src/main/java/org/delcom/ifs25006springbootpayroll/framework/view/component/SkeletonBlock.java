package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;

/**
 * Blok skeleton ringan untuk keadaan memuat tanpa spinner penuh layar.
 */
public class SkeletonBlock extends Div {

    public SkeletonBlock(int lines) {
        getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.5rem");
        for (int i = 0; i < Math.max(1, lines); i++) {
            Div line = new Div();
            line.addClassName("pr-skeleton");
            line.setWidth(i == lines - 1 ? "68%" : "100%");
            add(line);
        }
    }
}
