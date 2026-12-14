package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;

/**
 * Penunjuk tahapan proses run payroll dari Draf sampai Dibayar.
 */
public class RunStepper extends Div {

    public RunStepper(RunStatus currentStatus) {
        addClassName("pr-stepper");
        setWidthFull();
        getElement().setAttribute("aria-label", "Tahapan run payroll");
        RunStatus[] steps = RunStatus.values();
        int currentOrdinal = currentStatus.ordinal();
        for (int i = 0; i < steps.length; i++) {
            RunStatus step = steps[i];
            Div box = new Div();
            box.addClassName("pr-step");
            if (i < currentOrdinal || (currentStatus == RunStatus.PAID && i == steps.length - 1)) {
                box.addClassName("pr-step-done");
                Icon check = VaadinIcon.CHECK.create();
                check.setSize("14px");
                check.getElement().setAttribute("aria-hidden", "true");
                box.add(check);
            } else if (i == currentOrdinal) {
                box.addClassName("pr-step-active");
                box.getElement().setAttribute("aria-current", "step");
                box.add(new Span((i + 1) + "."));
            } else {
                box.add(new Span((i + 1) + "."));
            }
            box.add(new Span(label(step)));
            add(box);
        }
    }

    private static String label(RunStatus status) {
        return switch (status) {
            case DRAFT -> "Draf";
            case CALCULATED -> "Terhitung";
            case APPROVED -> "Disetujui";
            case PAID -> "Dibayar";
        };
    }
}
