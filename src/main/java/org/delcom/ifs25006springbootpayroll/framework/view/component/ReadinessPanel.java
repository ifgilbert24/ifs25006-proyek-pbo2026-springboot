package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import org.delcom.ifs25006springbootpayroll.domain.model.ReadinessIssue;
import org.delcom.ifs25006springbootpayroll.domain.model.Severity;

import java.util.List;

/**
 * Daftar pemeriksaan kesiapan data sebelum penghitungan atau persetujuan payroll.
 */
public class ReadinessPanel extends Div {

    public ReadinessPanel(List<ReadinessIssue> issues) {
        setId("readiness-panel");
        addClassName("pr-card");
        setWidthFull();

        long errorCount = issues.stream().filter(i -> i.severity() == Severity.ERROR).count();
        long warnCount = issues.stream().filter(i -> i.severity() == Severity.WARNING).count();

        H2 heading = new H2("Pemeriksaan Kesiapan Data (" + errorCount + " blokir, " + warnCount + " peringatan)");
        add(heading);

        if (issues.isEmpty()) {
            Paragraph ok = new Paragraph("Seluruh data karyawan dan absensi lengkap serta siap dihitung.");
            ok.addClassName("pr-small");
            add(ok);
            return;
        }

        for (ReadinessIssue issue : issues) {
            HorizontalLayout row = new HorizontalLayout();
            row.setWidthFull();
            row.setAlignItems(HorizontalLayout.Alignment.CENTER);
            row.getStyle()
                    .set("padding", "0.5rem 0")
                    .set("border-bottom", "1px solid var(--pr-border)");

            Span subject = new Span(issue.employeeLabel() + ": " + issue.message());
            subject.getStyle().set("flex", "1");

            row.add(StatusBadge.forSeverity(issue.severity()), subject);
            if (issue.routeTarget() != null && !issue.routeTarget().isBlank()) {
                Anchor fix = new Anchor(issue.routeTarget(), "Perbaiki");
                fix.getStyle().set("font-weight", "600").set("color", "var(--pr-primary)");
                row.add(fix);
            }
            add(row);
        }
    }
}
