package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAdjustmentRepository;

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
 * Implementasi JDBC repositori penyesuaian payroll bulanan.
 */
public class JdbcAdjustmentRepository implements IAdjustmentRepository {

    private final DataSource dataSource;

    public JdbcAdjustmentRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Adjustment save(Adjustment adj) {
        if (adj.getId() <= 0) {
            String sql = """
                    INSERT INTO adjustments
                    (employee_id, period_year, period_month, kind, name, amount, taxable, note, created_by, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, adj.getEmployeeId());
                ps.setInt(2, adj.getPeriodYear());
                ps.setInt(3, adj.getPeriodMonth());
                ps.setString(4, adj.getKind().name());
                ps.setString(5, adj.getName());
                ps.setLong(6, adj.getAmount());
                ps.setBoolean(7, adj.isTaxable());
                ps.setString(8, adj.getNote());
                ps.setInt(9, adj.getCreatedBy());
                ps.setTimestamp(10, JdbcSupport.toTimestamp(adj.getCreatedAt()));
                ps.executeUpdate();
                adj.setId(JdbcSupport.generatedId(ps));
                return adj;
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal menyimpan penyesuaian gaji.", ex);
            }
        }
        String sql = "UPDATE adjustments SET kind = ?, name = ?, amount = ?, taxable = ?, note = ? WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, adj.getKind().name());
            ps.setString(2, adj.getName());
            ps.setLong(3, adj.getAmount());
            ps.setBoolean(4, adj.isTaxable());
            ps.setString(5, adj.getNote());
            ps.setInt(6, adj.getId());
            ps.executeUpdate();
            return adj;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui penyesuaian gaji.", ex);
        }
    }

    @Override
    public Optional<Adjustment> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM adjustments WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil penyesuaian gaji.", ex);
        }
    }

    @Override
    public List<Adjustment> findByPeriod(int year, int month) {
        String sql = "SELECT * FROM adjustments WHERE period_year = ? AND period_month = ? ORDER BY id DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            try (ResultSet rs = ps.executeQuery()) {
                List<Adjustment> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar penyesuaian periode.", ex);
        }
    }

    @Override
    public List<Adjustment> findByEmployeeAndPeriod(int employeeId, int year, int month) {
        String sql = """
                SELECT * FROM adjustments
                WHERE employee_id = ? AND period_year = ? AND period_month = ?
                ORDER BY id
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, year);
            ps.setInt(3, month);
            try (ResultSet rs = ps.executeQuery()) {
                List<Adjustment> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil penyesuaian karyawan.", ex);
        }
    }

    @Override
    public List<Adjustment> findAll() {
        String sql = "SELECT * FROM adjustments ORDER BY id DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Adjustment> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil seluruh penyesuaian.", ex);
        }
    }

    @Override
    public List<Adjustment> findBy(Predicate<Adjustment> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM adjustments WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus penyesuaian gaji.", ex);
        }
    }

    private static Adjustment mapRow(ResultSet rs) throws SQLException {
        return new Adjustment(
                rs.getInt("id"),
                rs.getInt("employee_id"),
                rs.getInt("period_year"),
                rs.getInt("period_month"),
                AdjustmentKind.valueOf(rs.getString("kind")),
                rs.getString("name"),
                rs.getLong("amount"),
                rs.getBoolean("taxable"),
                rs.getString("note"),
                rs.getInt("created_by"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
