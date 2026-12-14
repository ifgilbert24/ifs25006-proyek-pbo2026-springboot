package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;

import java.util.List;
import java.util.Locale;

/**
 * Grafik garis mini (sparkline) berbasis SVG inline untuk kartu KPI.
 */
public class Sparkline extends Div {

    public Sparkline(String label, List<Long> values) {
        if (values == null || values.size() < 2) {
            return;
        }
        long min = values.stream().mapToLong(Long::longValue).min().orElse(0L);
        long max = values.stream().mapToLong(Long::longValue).max().orElse(1L);
        long range = Math.max(1L, max - min);

        int width = 120;
        int height = 30;
        StringBuilder pts = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            double x = (double) i / (values.size() - 1) * (width - 6) + 3;
            double y = height - 4 - ((double) (values.get(i) - min) / range) * (height - 8);
            if (!pts.isEmpty()) {
                pts.append(" ");
            }
            pts.append(String.format(Locale.US, "%.1f,%.1f", x, y));
        }

        getElement().setProperty("innerHTML",
                "<svg width='120' height='30' viewBox='0 0 120 30' role='img' aria-label='"
                        + escape(label) + "'>"
                        + "<polyline fill='none' stroke='var(--pr-accent)' stroke-width='2.25' "
                        + "stroke-linecap='round' stroke-linejoin='round' points='" + pts + "'/>"
                        + "</svg>");
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }
}
