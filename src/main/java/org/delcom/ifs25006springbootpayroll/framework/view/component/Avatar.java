package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.util.List;

/**
 * Avatar inisial nama pengguna berbentuk lingkaran aksesibel.
 */
public class Avatar extends Span {

    public Avatar(String fullName) {
        addClassName("pr-avatar");
        getElement().setAttribute("aria-hidden", "true");
        setText(initials(fullName));
    }

    public static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "PG";
        }
        List<String> parts = List.of(fullName.trim().split("\\s+"));
        if (parts.size() == 1) {
            return parts.getFirst().substring(0, Math.min(2, parts.getFirst().length())).toUpperCase();
        }
        return ("" + parts.getFirst().charAt(0) + parts.getLast().charAt(0)).toUpperCase();
    }
}
