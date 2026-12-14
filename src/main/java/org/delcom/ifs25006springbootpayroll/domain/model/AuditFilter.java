package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;

import java.time.LocalDate;

/**
 * Kriteria pencarian log audit.
 */
public record AuditFilter(
        LocalDate fromDate,
        LocalDate toDate,
        String actorQuery,
        AuditAction action
) {
}
