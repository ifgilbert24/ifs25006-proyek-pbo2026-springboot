package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Implementasi JDBC repositori pengguna aplikasi.
 */
public class JdbcUserRepository implements IUserRepository {

    private final DataSource dataSource;

    public JdbcUserRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public User save(User user) {
        if (user.getId() <= 0) {
            String sql = """
                    INSERT INTO users (username, password_hash, full_name, role, photo_path,
                                       active, must_change_password, failed_attempts, locked_until, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindUser(ps, user);
                ps.setTimestamp(10, JdbcSupport.toTimestamp(user.getCreatedAt()));
                ps.executeUpdate();
                user.setId(JdbcSupport.generatedId(ps));
                return user;
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal menyimpan pengguna baru.", ex);
            }
        }
        String sql = """
                UPDATE users
                SET username = ?, password_hash = ?, full_name = ?, role = ?, photo_path = ?,
                    active = ?, must_change_password = ?, failed_attempts = ?, locked_until = ?
                WHERE id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindUser(ps, user);
            ps.setInt(10, user.getId());
            ps.executeUpdate();
            return user;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui data pengguna.", ex);
        }
    }

    @Override
    public Optional<User> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM users WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca pengguna berdasarkan ID.", ex);
        }
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari pengguna berdasarkan username.", ex);
        }
    }

    @Override
    public long countActiveByRole(Role role) {
        String sql = "SELECT COUNT(*) FROM users WHERE active = TRUE AND role = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghitung pengguna aktif.", ex);
        }
    }

    @Override
    public List<User> findAll() {
        String sql = "SELECT * FROM users ORDER BY id";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<User> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar pengguna.", ex);
        }
    }

    @Override
    public List<User> findBy(Predicate<User> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM users WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus pengguna.", ex);
        }
    }

    private static void bindUser(PreparedStatement ps, User user) throws SQLException {
        ps.setString(1, user.getUsername());
        ps.setString(2, user.getPasswordHash());
        ps.setString(3, user.getFullName());
        ps.setString(4, user.getRole().name());
        ps.setString(5, user.getPhotoPath());
        ps.setBoolean(6, user.isActive());
        ps.setBoolean(7, user.isMustChangePassword());
        ps.setInt(8, user.getFailedAttempts());
        ps.setTimestamp(9, JdbcSupport.toTimestamp(user.getLockedUntil()));
    }

    private static User mapRow(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("full_name"),
                Role.valueOf(rs.getString("role")),
                rs.getString("photo_path"),
                rs.getBoolean("active"),
                rs.getBoolean("must_change_password"),
                rs.getInt("failed_attempts"),
                JdbcSupport.toLocalDateTime(rs.getTimestamp("locked_until")),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
