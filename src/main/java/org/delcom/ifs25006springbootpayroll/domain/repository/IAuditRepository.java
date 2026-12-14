package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;

import java.util.List;

/**
 * Kontrak repositori log audit bersifat append-only.
 */
public interface IAuditRepository {

    AuditLog append(AuditLog log);

    List<AuditLog> search(AuditFilter filter, int offset, int limit);

    long count(AuditFilter filter);
}
