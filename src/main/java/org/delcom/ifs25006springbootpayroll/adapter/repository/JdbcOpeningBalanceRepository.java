package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;
import org.delcom.ifs25006springbootpayroll.domain.repository.IOpeningBalanceRepository;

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
 * Implementasi JDBC repositori saldo awal tahun berjalan.
 */
public class JdbcOpeningBalanceRepository implements IOpeningBalanceRepository {

    private final DataSource dataSource;

    public JdbcOpeningBalanceRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public OpeningBalance save(OpeningBalance ob) {
        if (ob.getId() <= 0) {
            String sql = """
                    INSERT INTO ytd_opening_balances
                    (employee_id, year, months_covered, gross_income, employee_jht_jp, pph21_paid)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """;
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, ob.getEmployeeId());
                ps.setInt(2, ob.getYear());
                ps.setInt(3, ob.getMonthsCovered());
                ps.setLong(4, ob.getGrossIncome());
                ps.setLong(5, ob.getEmployeeJhtJp());
                ps.setLong(6, ob.getPph21Paid());
                ps.executeUpdate();
                ob.setId(JdbcSupport.generatedId(ps));
                return ob;
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal menyimpan saldo awal.", ex);
            }
        }
        String sql = """
                UPDATE ytd_opening_balances
                SET months_covered = ?, gross_income = ?, employee_jht_jp = ?, pph21_paid = ?
                WHERE id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, ob.getMonthsCovered());
            ps.setLong(2, ob.getGrossIncome());
            ps.setLong(3, ob.getEmployeeJhtJp());
            ps.setLong(4, ob.getPph21Paid());
            ps.setInt(5, ob.getId());
            ps.executeUpdate();
            return ob;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui saldo awal.", ex);
        }
    }

    @Override
    public Optional<OpeningBalance> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM ytd_opening_balances WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil saldo awal.", ex);
        }
    }

    @Override
    public Optional<OpeningBalance> findByEmployeeAndYear(int employeeId, int year) {
        String sql = "SELECT * FROM ytd_opening_balances WHERE employee_id = ? AND year = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari saldo awal karyawan.", ex);
        }
    }

    @Override
    public List<OpeningBalance> findAll() {
        String sql = "SELECT * FROM ytd_opening_balances ORDER BY year DESC, employee_id";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<OpeningBalance> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar saldo awal.", ex);
        }
    }

    @Override
    public List<OpeningBalance> findBy(Predicate<OpeningBalance> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM ytd_opening_balances WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus saldo awal.", ex);
        }
    }

    private static OpeningBalance mapRow(ResultSet rs) throws SQLException {
        return new OpeningBalance(
                rs.getInt("id"),
                rs.getInt("employee_id"),
                rs.getInt("year"),
                rs.getInt("months_covered"),
                rs.getLong("gross_income"),
                rs.getLong("employee_jht_jp"),
                rs.getLong("pph21_paid")
        );
    }
}
