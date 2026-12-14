package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementasi JDBC repositori log audit bersifat append-only.
 */
public class JdbcAuditRepository implements IAuditRepository {

    private final DataSource dataSource;

    public JdbcAuditRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public AuditLog append(AuditLog log) {
        String sql = """
                INSERT INTO audit_logs (actor_user_id, actor_name, action, entity_type, entity_id, detail, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        String safeDetail = AuditLog.truncateDetail(log.detail());
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, log.actorUserId());
            ps.setString(2, log.actorName());
            ps.setString(3, log.action().name());
            ps.setString(4, log.entityType());
            ps.setString(5, log.entityId());
            ps.setString(6, safeDetail);
            ps.setTimestamp(7, Timestamp.valueOf(log.createdAt()));
            ps.executeUpdate();
            int id = JdbcSupport.generatedId(ps);
            return new AuditLog(
                    id, log.actorUserId(), log.actorName(), log.action(),
                    log.entityType(), log.entityId(), safeDetail, log.createdAt()
            );
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencatat log audit.", ex);
        }
    }

    @Override
    public List<AuditLog> search(AuditFilter filter, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT * FROM audit_logs WHERE 1=1");
        List<Object> params = new ArrayList<>();
        appendFilter(filter, sql, params);
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<AuditLog> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new AuditLog(
                            rs.getInt("id"),
                            rs.getInt("actor_user_id"),
                            rs.getString("actor_name"),
                            AuditAction.valueOf(rs.getString("action")),
                            rs.getString("entity_type"),
                            rs.getString("entity_id"),
                            rs.getString("detail"),
                            rs.getTimestamp("created_at").toLocalDateTime()
                    ));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari log audit.", ex);
        }
    }

    @Override
    public long count(AuditFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM audit_logs WHERE 1=1");
        List<Object> params = new ArrayList<>();
        appendFilter(filter, sql, params);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghitung log audit.", ex);
        }
    }

    private static void appendFilter(AuditFilter filter, StringBuilder sql, List<Object> params) {
        if (filter == null) {
            return;
        }
        if (filter.fromDate() != null) {
            sql.append(" AND created_at >= ?");
            params.add(Timestamp.valueOf(filter.fromDate().atStartOfDay()));
        }
        if (filter.toDate() != null) {
            sql.append(" AND created_at < ?");
            params.add(Timestamp.valueOf(filter.toDate().plusDays(1).atStartOfDay()));
        }
        if (filter.actorQuery() != null && !filter.actorQuery().trim().isEmpty()) {
            sql.append(" AND LOWER(actor_name) LIKE LOWER(?)");
            params.add("%" + filter.actorQuery().trim() + "%");
        }
        if (filter.action() != null) {
            sql.append(" AND action = ?");
            params.add(filter.action().name());
        }
    }

    private static void bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }
}
