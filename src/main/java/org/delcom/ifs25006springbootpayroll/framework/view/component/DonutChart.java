package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;

import java.util.List;
import java.util.Locale;

/**
 * Grafik donat proporsi biaya berbasis SVG inline dengan legenda teks aksesibel.
 */
public class DonutChart extends Div {

    public record Slice(String label, long value, String formattedValue, String colorCss) {}

    public DonutChart(String title, String centerCaption, List<Slice> slices) {
        addClassName("pr-chart-wrap");
        H2 heading = new H2(title);
        heading.getStyle().set("margin-bottom", "0.75rem");
        add(heading);

        long total = slices.stream().mapToLong(s -> Math.max(0L, s.value())).sum();
        if (slices.isEmpty() || total == 0L) {
            Div empty = new Div();
            empty.addClassName("pr-small");
            empty.setText("Belum ada komposisi angka untuk periode ini.");
            add(empty);
            return;
        }

        double radius = 52.0;
        double circumference = 2.0 * Math.PI * radius;
        double offset = 0.0;

        StringBuilder arcs = new StringBuilder();
        StringBuilder legend = new StringBuilder();
        for (Slice slice : slices) {
            long val = Math.max(0L, slice.value());
            double ratio = (double) val / total;
            double length = ratio * circumference;
            double pct = ratio * 100.0;

            if (val > 0) {
                arcs.append(String.format(Locale.US,
                        "<circle cx='70' cy='70' r='52' fill='transparent' stroke='%s' stroke-width='18' "
                                + "stroke-dasharray='%.2f %.2f' stroke-dashoffset='%.2f' transform='rotate(-90 70 70)'>"
                                + "<title>%s: %s (%.1f%%)</title></circle>",
                        escape(slice.colorCss()), length, circumference, -offset,
                        escape(slice.label()), escape(slice.formattedValue()), pct));
                offset += length;
            }

            legend.append("<span class='pr-legend-item'>")
                    .append("<span class='pr-legend-dot' style='background:").append(escape(slice.colorCss())).append(";'></span>")
                    .append("<span>").append(escape(slice.label())).append(": <strong>")
                    .append(escape(slice.formattedValue())).append("</strong> (")
                    .append(String.format(Locale.forLanguageTag("id-ID"), "%.1f%%", pct))
                    .append(")</span></span>");
        }

        Div body = new Div();
        body.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("align-items", "center").set("gap", "1.25rem");
        body.getElement().setProperty("innerHTML",
                "<svg width='140' height='140' viewBox='0 0 140 140' role='img' aria-label='" + escape(title) + "'>"
                        + "<circle cx='70' cy='70' r='52' fill='transparent' stroke='var(--pr-border)' stroke-width='18'/>"
                        + arcs
                        + "<text x='70' y='74' text-anchor='middle' font-size='11' font-weight='700' fill='var(--pr-ink)'>"
                        + escape(centerCaption) + "</text>"
                        + "</svg>"
                        + "<div class='pr-chart-legend' style='flex-direction:column; margin-top:0;'>" + legend + "</div>");
        add(body);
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
