package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementasi JDBC repositori aturan payroll dan tabel TER berversi.
 */
public class JdbcRuleRepository implements IRuleRepository {

    private final DataSource dataSource;

    public JdbcRuleRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public PayrollRules loadRules(LocalDate asOf) {
        List<RuleEntry> entries = findAllRules();
        Map<String, List<TerRate>> terMap = new LinkedHashMap<>();
        String sql = """
                SELECT category, lower_bound, upper_bound, rate, effective_from
                FROM tax_ter_rates
                WHERE effective_from <= ?
                ORDER BY category, lower_bound
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(asOf));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long upperRaw = rs.getLong("upper_bound");
                    Long upper = rs.wasNull() ? null : upperRaw;
                    TerRate rate = new TerRate(
                            rs.getString("category"),
                            rs.getLong("lower_bound"),
                            upper,
                            rs.getBigDecimal("rate"),
                            rs.getDate("effective_from").toLocalDate()
                    );
                    terMap.computeIfAbsent(rate.category(), k -> new ArrayList<>()).add(rate);
                }
            }
            return RuleAssembler.assemble(asOf, entries, terMap);
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memuat tabel tarif TER.", ex);
        }
    }

    @Override
    public List<RuleEntry> findAllRules() {
        String sql = "SELECT code, value, effective_from, source_note FROM payroll_rules ORDER BY code, effective_from DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<RuleEntry> list = new ArrayList<>();
            while (rs.next()) {
                list.add(new RuleEntry(
                        rs.getString("code"),
                        rs.getString("value"),
                        rs.getDate("effective_from").toLocalDate(),
                        rs.getString("source_note")
                ));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar aturan payroll.", ex);
        }
    }

    @Override
    public List<TerRate> findTerRates(String category, LocalDate asOf) {
        String sql = """
                SELECT category, lower_bound, upper_bound, rate, effective_from
                FROM tax_ter_rates
                WHERE category = ? AND effective_from <= ?
                ORDER BY lower_bound
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, category);
            ps.setDate(2, Date.valueOf(asOf));
            try (ResultSet rs = ps.executeQuery()) {
                List<TerRate> list = new ArrayList<>();
                while (rs.next()) {
                    long upperRaw = rs.getLong("upper_bound");
                    Long upper = rs.wasNull() ? null : upperRaw;
                    list.add(new TerRate(
                            rs.getString("category"),
                            rs.getLong("lower_bound"),
                            upper,
                            rs.getBigDecimal("rate"),
                            rs.getDate("effective_from").toLocalDate()
                    ));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil tabel TER kategori " + category + ".", ex);
        }
    }

    @Override
    public void saveRuleVersion(RuleEntry entry) {
        String delSql = "DELETE FROM payroll_rules WHERE code = ? AND effective_from = ?";
        String insSql = "INSERT INTO payroll_rules (code, value, effective_from, source_note) VALUES (?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement del = conn.prepareStatement(delSql)) {
                    del.setString(1, entry.code());
                    del.setDate(2, Date.valueOf(entry.effectiveFrom()));
                    del.executeUpdate();
                }
                try (PreparedStatement ins = conn.prepareStatement(insSql)) {
                    ins.setString(1, entry.code());
                    ins.setString(2, entry.value());
                    ins.setDate(3, Date.valueOf(entry.effectiveFrom()));
                    ins.setString(4, entry.sourceNote());
                    ins.executeUpdate();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan versi aturan baru.", ex);
        }
    }
}
