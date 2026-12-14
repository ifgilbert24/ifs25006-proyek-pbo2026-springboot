package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;

import java.util.List;
import java.util.Locale;

/**
 * Grafik waterfall SVG inline yang merangkum alur Bruto menuju Potongan, PPh 21, dan Gaji Bersih.
 */
public class WaterfallChart extends Div {

    public record Step(String label, long amount, boolean subtraction, String formatted, String colorVar) {
    }

    public WaterfallChart(String title, long gross, long deductions, long pph21, long net,
                          String grossFmt, String dedFmt, String taxFmt, String netFmt) {
        addClassName("pr-chart-wrap");
        if (title != null && !title.isBlank()) {
            H2 heading = new H2(title);
            heading.getStyle().set("margin-bottom", "0.5rem");
            add(heading);
        }

        List<Step> steps = List.of(
                new Step("Bruto", Math.max(0L, gross), false, grossFmt, "var(--pr-primary)"),
                new Step("Potongan", Math.max(0L, deductions), true, dedFmt, "var(--pr-status-calc-fg)"),
                new Step("PPh 21", Math.abs(pph21), pph21 >= 0L, taxFmt, "var(--pr-danger-fg)"),
                new Step("Neto", Math.max(0L, net), false, netFmt, "var(--pr-status-paid-fg)")
        );

        long peak = Math.max(1L, Math.max(gross, net));
        int svgW = 560;
        int svgH = 175;
        int plotTop = 18;
        int plotH = 112;
        int colW = svgW / steps.size();

        StringBuilder bars = new StringBuilder();
        StringBuilder legend = new StringBuilder("<div class='pr-chart-legend'>");
        long running = gross;

        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            int x = i * colW + 26;
            int barW = Math.max(36, colW - 52);

            double topVal;
            double botVal;
            if (i == 0) {
                topVal = gross;
                botVal = 0;
            } else if (i == steps.size() - 1) {
                topVal = net;
                botVal = 0;
            } else if (step.subtraction()) {
                topVal = running;
                running = Math.max(0L, running - step.amount());
                botVal = running;
            } else {
                botVal = running;
                running = running + step.amount();
                topVal = running;
            }

            double yTop = plotTop + (1.0 - Math.min(1.0, topVal / (double) peak)) * plotH;
            double yBot = plotTop + (1.0 - Math.min(1.0, botVal / (double) peak)) * plotH;
            double h = Math.max(4.0, Math.abs(yBot - yTop));

            bars.append(String.format(Locale.US,
                    "<rect x='%d' y='%.1f' width='%d' height='%.1f' rx='6' fill='%s'/>",
                    x, Math.min(yTop, yBot), barW, h, step.colorVar()));
            bars.append(String.format(Locale.US,
                    "<text x='%d' y='%d' text-anchor='middle' font-size='12' font-weight='600' fill='var(--pr-ink)'>%s</text>",
                    x + barW / 2, svgH - 22, escape(step.label())));
            bars.append(String.format(Locale.US,
                    "<text x='%d' y='%d' text-anchor='middle' font-size='11' fill='var(--pr-muted)'>%s</text>",
                    x + barW / 2, svgH - 6, escape(step.formatted())));

            legend.append("<span class='pr-legend-item'><span class='pr-legend-dot' style='background:")
                    .append(step.colorVar()).append("'></span>").append(escape(step.label()))
                    .append(": <strong>").append(escape(step.formatted())).append("</strong></span>");
        }
        legend.append("</div>");

        Div svgHost = new Div();
        svgHost.getElement().setProperty("innerHTML",
                "<svg width='560' height='175' viewBox='0 0 560 175' role='img' aria-label='"
                        + escape(title == null ? "Grafik komposisi gaji" : title) + "'>"
                        + "<line x1='12' y1='130' x2='548' y2='130' stroke='var(--pr-border)' stroke-width='1.5'/>"
                        + bars + "</svg>" + legend);
        add(svgHost);
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }
}
