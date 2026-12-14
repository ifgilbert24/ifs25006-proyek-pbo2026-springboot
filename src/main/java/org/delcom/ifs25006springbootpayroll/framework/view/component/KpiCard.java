package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.util.List;

/**
 * Kartu KPI modern dengan nilai utama, badge delta perubahan, dan sparkline opsional.
 */
public class KpiCard extends Div {

    public KpiCard(String title, String value, String subtitle, String deltaText, boolean deltaPositive, List<Long> trend) {
        addClassName("pr-kpi-card");

        Span titleSpan = new Span(title);
        titleSpan.addClassName("pr-small");

        Div top = new Div(titleSpan);
        top.addClassName("pr-kpi-top");
        if (deltaText != null && !deltaText.isBlank()) {
            Span delta = new Span(deltaText);
            delta.addClassName(deltaPositive ? "pr-kpi-delta-up" : "pr-kpi-delta-down");
            top.add(delta);
        }

        Span valSpan = new Span(value);
        valSpan.addClassName("pr-kpi-val");

        Span subSpan = new Span(subtitle == null ? "" : subtitle);
        subSpan.addClassName("pr-small");

        add(top, valSpan, subSpan);
        if (trend != null && trend.size() >= 2) {
            add(new Sparkline("Tren " + title, trend));
        }
    }
}
