package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;

/**
 * Lencana status yang selalu memadukan warna kontras tinggi dengan ikon dan teks eksplisit.
 */
public class StatusBadge extends Span {

    private StatusBadge(VaadinIcon iconType, String text, String styleClass) {
        addClassName("pr-badge");
        addClassName(styleClass);
        Icon icon = iconType.create();
        icon.setSize("14px");
        icon.getElement().setAttribute("aria-hidden", "true");
        add(icon, new Span(text));
    }

    public static StatusBadge forRun(RunStatus status) {
        return switch (status) {
            case DRAFT -> new StatusBadge(VaadinIcon.FILE_TEXT_O, "Draf", "pr-badge-draft");
            case CALCULATED -> new StatusBadge(VaadinIcon.CALC, "Terhitung", "pr-badge-calculated");
            case APPROVED -> new StatusBadge(VaadinIcon.CHECK_CIRCLE_O, "Disetujui", "pr-badge-approved");
            case PAID -> new StatusBadge(VaadinIcon.CHECK_CIRCLE, "Dibayar", "pr-badge-paid");
        };
    }

    public static StatusBadge forEmployee(EmployeeStatus status) {
        return switch (status) {
            case ACTIVE -> new StatusBadge(VaadinIcon.CHECK_CIRCLE, "Aktif", "pr-badge-paid");
            case INACTIVE -> new StatusBadge(VaadinIcon.MINUS_CIRCLE, "Nonaktif", "pr-badge-draft");
        };
    }

    public static StatusBadge forSeverity(Severity severity) {
        return switch (severity) {
            case ERROR -> new StatusBadge(VaadinIcon.EXCLAMATION_CIRCLE, "Blokir", "pr-badge-error");
            case WARNING -> new StatusBadge(VaadinIcon.WARNING, "Peringatan", "pr-badge-calculated");
        };
    }

    public static StatusBadge danger(String text) {
        return new StatusBadge(VaadinIcon.EXCLAMATION_CIRCLE, text, "pr-badge-error");
    }

    public static StatusBadge info(String text) {
        return new StatusBadge(VaadinIcon.INFO_CIRCLE_O, text, "pr-badge-approved");
    }
}
