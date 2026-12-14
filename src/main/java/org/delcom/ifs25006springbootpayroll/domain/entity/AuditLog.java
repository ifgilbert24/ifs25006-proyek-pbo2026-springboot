package org.delcom.ifs25006springbootpayroll.domain.entity;

import java.time.LocalDateTime;

/**
 * Catatan log audit bersifat append-only tanpa nilai sensitif mentah.
 */
public record AuditLog(
        int id,
        int actorUserId,
        String actorName,
        AuditAction action,
        String entityType,
        String entityId,
        String detail,
        LocalDateTime createdAt
) {
    public static String truncateDetail(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500);
    }
}
