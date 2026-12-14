package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAiFeedbackRepository;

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
 * Implementasi JDBC repositori umpan balik kualitas AI.
 */
public class JdbcAiFeedbackRepository implements IAiFeedbackRepository {

    private final DataSource dataSource;

    public JdbcAiFeedbackRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public AiFeedback save(AiFeedback feedback) {
        String sql = "INSERT INTO ai_feedback (user_id, feature_code, helpful, reason, created_at) VALUES (?, ?, ?, ?, ?)";
        String reason = truncate(feedback.reason(), 300);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, feedback.userId());
            ps.setString(2, feedback.featureCode());
            ps.setBoolean(3, feedback.helpful());
            ps.setString(4, reason);
            ps.setTimestamp(5, Timestamp.valueOf(feedback.createdAt()));
            ps.executeUpdate();
            int id = JdbcSupport.generatedId(ps);
            return new AiFeedback(id, feedback.userId(), feedback.featureCode(), feedback.helpful(), reason, feedback.createdAt());
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan umpan balik AI.", ex);
        }
    }

    @Override
    public List<AiFeedback> findRecent(int limit) {
        String sql = "SELECT * FROM ai_feedback ORDER BY created_at DESC, id DESC LIMIT ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                List<AiFeedback> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new AiFeedback(
                            rs.getInt("id"),
                            rs.getInt("user_id"),
                            rs.getString("feature_code"),
                            rs.getBoolean("helpful"),
                            rs.getString("reason"),
                            rs.getTimestamp("created_at").toLocalDateTime()
                    ));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memuat umpan balik AI.", ex);
        }
    }

    @Override
    public long countHelpful(boolean helpful) {
        String sql = "SELECT COUNT(*) FROM ai_feedback WHERE helpful = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, helpful);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghitung umpan balik AI.", ex);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max);
    }
}
