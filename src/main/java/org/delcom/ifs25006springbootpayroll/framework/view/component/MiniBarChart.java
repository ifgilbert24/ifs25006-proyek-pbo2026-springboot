package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;

import java.util.List;

/**
 * Grafik batang horizontal ringan berbasis SVG inline tanpa library eksternal.
 */
public class MiniBarChart extends Div {

    public record BarPoint(String label, long value, String formattedValue) {}

    public MiniBarChart(String title, List<BarPoint> points) {
        addClassName("pr-chart-wrap");
        H2 heading = new H2(title);
        heading.getStyle().set("margin-bottom", "0.75rem");
        add(heading);

        long max = points.stream().mapToLong(BarPoint::value).map(v -> Math.max(0L, v)).max().orElse(0L);
        if (points.isEmpty() || max == 0L) {
            Div empty = new Div();
            empty.addClassName("pr-small");
            empty.setText("Belum ada data untuk ditampilkan dalam grafik.");
            add(empty);
            return;
        }

        int count = points.size();
        int svgWidth = 600;
        int svgHeight = 170;
        int padX = 24;
        int plotWidth = svgWidth - padX * 2;
        int slotWidth = plotWidth / count;
        int barWidth = Math.min(48, Math.max(18, slotWidth - 18));
        int baseLineY = 132;
        int maxBarHeight = 104;

        StringBuilder bars = new StringBuilder();
        StringBuilder legend = new StringBuilder();
        for (int i = 0; i < count; i++) {
            BarPoint p = points.get(i);
            long val = Math.max(0L, p.value());
            int barHeight = Math.max(4, (int) Math.round((double) val / max * maxBarHeight));
            int x = padX + i * slotWidth + (slotWidth - barWidth) / 2;
            int y = baseLineY - barHeight;
            int centerX = x + barWidth / 2;

            bars.append("<g>")
                    .append("<title>").append(escape(p.label())).append(": ").append(escape(p.formattedValue())).append("</title>")
                    .append("<rect x='").append(x).append("' y='").append(y)
                    .append("' width='").append(barWidth).append("' height='").append(barHeight)
                    .append("' rx='6' fill='var(--pr-primary)' opacity='0.9'></rect>")
                    .append("<text x='").append(centerX).append("' y='").append(baseLineY + 18)
                    .append("' text-anchor='middle' font-size='11' fill='var(--pr-muted)'>")
                    .append(escape(p.label())).append("</text>")
                    .append("</g>");

            legend.append("<span class='pr-legend-item'>")
                    .append("<span class='pr-legend-dot' style='background:var(--pr-primary);'></span>")
                    .append("<span>").append(escape(p.label())).append(": <strong>")
                    .append(escape(p.formattedValue())).append("</strong></span></span>");
        }

        Div svgHost = new Div();
        svgHost.getElement().setProperty("innerHTML",
                "<svg viewBox='0 0 " + svgWidth + " " + svgHeight + "' role='img' aria-label='" + escape(title) + "'>"
                        + "<line x1='" + padX + "' y1='" + baseLineY + "' x2='" + (svgWidth - padX) + "' y2='" + baseLineY
                        + "' stroke='var(--pr-border)' stroke-width='1.5'/>"
                        + bars
                        + "</svg>"
                        + "<div class='pr-chart-legend'>" + legend + "</div>");
        add(svgHost);
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
