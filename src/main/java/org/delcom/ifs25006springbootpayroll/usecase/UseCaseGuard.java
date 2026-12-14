package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ForbiddenException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Pembantu bersama untuk pemeriksaan izin peran dan pencatatan log audit.
 */
final class UseCaseGuard {

    private UseCaseGuard() {
    }

    static void require(User actor, Permission permission) {
        if (actor == null || !actor.isActive() || !actor.getRole().can(permission)) {
            throw new ForbiddenException("Anda tidak memiliki akses ke fitur ini.");
        }
    }

    static void audit(
            IAuditRepository auditRepo,
            Clock clock,
            User actor,
            AuditAction action,
            String entityType,
            String entityId,
            String detail
    ) {
        auditRepo.append(new AuditLog(
                0,
                actor.getId(),
                actor.getFullName(),
                action,
                entityType,
                entityId,
                detail,
                LocalDateTime.now(clock)
        ));
    }
}
