package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;

import java.time.Clock;
import java.util.List;

/**
 * Pencarian dan pencatatan log audit aplikasi penggajian.
 */
public class AuditUseCase {

    private final IAuditRepository auditRepository;
    private final Clock clock;

    public AuditUseCase(IAuditRepository auditRepository, Clock clock) {
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public void record(User actor, AuditAction action, String entityType, String entityId, String detail) {
        UseCaseGuard.audit(auditRepository, clock, actor, action, entityType, entityId, detail);
    }

    public List<AuditLog> search(User actor, AuditFilter filter, int offset, int limit) {
        UseCaseGuard.require(actor, Permission.VIEW_AUDIT_LOG);
        return auditRepository.search(filter, offset, limit);
    }

    public long count(User actor, AuditFilter filter) {
        UseCaseGuard.require(actor, Permission.VIEW_AUDIT_LOG);
        return auditRepository.count(filter);
    }
}
