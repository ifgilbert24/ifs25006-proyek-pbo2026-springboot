package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Implementasi repositori log audit append-only dalam memori.
 */
public class InMemoryAuditRepository implements IAuditRepository {

    private final AtomicInteger seq = new AtomicInteger(0);
    private final List<AuditLog> logs = new ArrayList<>();

    @Override
    public synchronized AuditLog append(AuditLog log) {
        AuditLog stored = new AuditLog(
                seq.incrementAndGet(),
                log.actorUserId(),
                log.actorName(),
                log.action(),
                log.entityType(),
                log.entityId(),
                AuditLog.truncateDetail(log.detail()),
                log.createdAt()
        );
        logs.add(stored);
        return stored;
    }

    @Override
    public synchronized List<AuditLog> search(AuditFilter filter, int offset, int limit) {
        return filtered(filter).stream()
                .sorted(Comparator.comparing(AuditLog::createdAt).reversed()
                        .thenComparing(AuditLog::id, Comparator.reverseOrder()))
                .skip(offset)
                .limit(limit)
                .toList();
    }

    @Override
    public synchronized long count(AuditFilter filter) {
        return filtered(filter).size();
    }

    private List<AuditLog> filtered(AuditFilter filter) {
        if (filter == null) {
            return List.copyOf(logs);
        }
        String actorQ = filter.actorQuery() == null ? "" : filter.actorQuery().trim().toLowerCase(Locale.ROOT);
        return logs.stream()
                .filter(l -> {
                    LocalDate day = l.createdAt().toLocalDate();
                    boolean okFrom = filter.fromDate() == null || !day.isBefore(filter.fromDate());
                    boolean okTo = filter.toDate() == null || !day.isAfter(filter.toDate());
                    boolean okActor = actorQ.isEmpty() || l.actorName().toLowerCase(Locale.ROOT).contains(actorQ);
                    boolean okAction = filter.action() == null || l.action() == filter.action();
                    return okFrom && okTo && okActor && okAction;
                })
                .toList();
    }
}
