package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/**
 * Kartu penampil hasil asisten AI lengkap dengan badge, skeleton loading, dan catatan penafian.
 */
public class AiInsightCard extends Div {

    private final Span titleSpan = new Span();
    private final Div bodyDiv = new Div();
    private final Span disclaimerSpan = new Span(
            "Hasil AI bersifat saran dan hanya memakai data teragregasi tanpa NIK, NPWP, atau rekening."
    );

    public AiInsightCard(String title) {
        addClassName("pr-ai-card");
        addClassName("pr-no-print");
        setWidthFull();
        setVisible(false);

        Span badge = new Span("Dibantu AI");
        badge.addClassName("pr-ai-badge");

        titleSpan.setText(title);
        titleSpan.getStyle().set("font-weight", "600");

        Div header = new Div(titleSpan, badge);
        header.addClassName("pr-ai-header");

        bodyDiv.addClassName("pr-ai-body");
        bodyDiv.getElement().setAttribute("aria-live", "polite");

        disclaimerSpan.addClassName("pr-small");

        add(header, bodyDiv, disclaimerSpan);
    }

    public void showResult(String title, String content) {
        titleSpan.setText(title);
        bodyDiv.removeAll();
        bodyDiv.setText(content);
        setVisible(true);
    }

    public void showDisabledOrError(String message) {
        bodyDiv.removeAll();
        Div banner = new Div();
        banner.addClassName("pr-banner");
        banner.addClassName("pr-banner-warn");
        banner.setText(message);
        bodyDiv.add(banner);
        setVisible(true);
    }
}
