package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Kartu wadah standar dengan latar putih, border halus, dan radius konsisten.
 */
public class PageCard extends VerticalLayout {

    public PageCard(Component... children) {
        addClassName("pr-card");
        setPadding(false);
        setSpacing(true);
        setWidthFull();
        if (children != null && children.length > 0) {
            add(children);
        }
    }
}
