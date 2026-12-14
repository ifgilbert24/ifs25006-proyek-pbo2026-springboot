package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;

import java.util.Locale;

/**
 * Indikator cincin persentase berbasis SVG inline untuk kesiapan periode payroll.
 */
public class RingProgress extends Div {

    public RingProgress(String label, int percent) {
        int clamped = Math.max(0, Math.min(100, percent));
        double r = 34.0;
        double circ = 2.0 * Math.PI * r;
        double dash = circ * (clamped / 100.0);
        String color = clamped == 100 ? "var(--pr-status-paid-fg)" : "var(--pr-primary)";

        getElement().setProperty("innerHTML",
                String.format(Locale.US,
                        "<div style='display:flex;align-items:center;gap:0.85rem;'>"
                                + "<svg width='84' height='84' viewBox='0 0 84 84' role='img' aria-label='%s %d persen'>"
                                + "<circle cx='42' cy='42' r='34' fill='transparent' stroke='var(--pr-border)' stroke-width='8'/>"
                                + "<circle cx='42' cy='42' r='34' fill='transparent' stroke='%s' stroke-width='8' "
                                + "stroke-dasharray='%.2f %.2f' stroke-linecap='round' transform='rotate(-90 42 42)'/>"
                                + "<text x='42' y='46' text-anchor='middle' font-size='14' font-weight='700' fill='var(--pr-ink)'>%d%%</text>"
                                + "</svg>"
                                + "<div><div style='font-weight:700;'>%s</div><div class='pr-small'>%d%% siap dihitung</div></div>"
                                + "</div>",
                        escape(label), clamped, color, dash, circ, clamped, escape(label), clamped));
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }
}
