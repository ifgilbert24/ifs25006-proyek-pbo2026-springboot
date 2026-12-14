package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.delcom.ifs25006springbootpayroll.domain.port.IFieldCipher;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Implementasi JDBC repositori run payroll, item slip snapshot, dan baris komponen gaji.
 */
public class JdbcPayrollRepository implements IPayrollRepository {

    private final DataSource dataSource;
    private final IFieldCipher cipher;

    public JdbcPayrollRepository(DataSource dataSource, IFieldCipher cipher) {
        this.dataSource = dataSource;
        this.cipher = cipher;
    }

    @Override
    public PayrollRun save(PayrollRun run) {
        if (run.getId() <= 0) {
            String sql = """
                    INSERT INTO payroll_runs
                    (period_year, period_month, status, working_days, created_by, calculated_by, calculated_at,
                     approved_by, approved_at, paid_by, paid_at, reject_reason, rules_effective_date,
                     total_gross, total_deductions, total_net, total_pph21, total_employer_cost, version, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, run.getPeriodYear());
                ps.setInt(2, run.getPeriodMonth());
                ps.setString(3, run.getStatus().name());
                ps.setInt(4, run.getWorkingDays());
                ps.setInt(5, run.getCreatedBy());
                JdbcSupport.setNullableInt(ps, 6, run.getCalculatedBy());
                ps.setTimestamp(7, JdbcSupport.toTimestamp(run.getCalculatedAt()));
                JdbcSupport.setNullableInt(ps, 8, run.getApprovedBy());
                ps.setTimestamp(9, JdbcSupport.toTimestamp(run.getApprovedAt()));
                JdbcSupport.setNullableInt(ps, 10, run.getPaidBy());
                ps.setTimestamp(11, JdbcSupport.toTimestamp(run.getPaidAt()));
                ps.setString(12, run.getRejectReason());
                ps.setDate(13, JdbcSupport.toDate(run.getRulesEffectiveDate()));
                ps.setLong(14, run.getTotalGross());
                ps.setLong(15, run.getTotalDeductions());
                ps.setLong(16, run.getTotalNet());
                ps.setLong(17, run.getTotalPph21());
                ps.setLong(18, run.getTotalEmployerCost());
                ps.setInt(19, run.getVersion());
                ps.setTimestamp(20, JdbcSupport.toTimestamp(run.getCreatedAt()));
                ps.executeUpdate();
                run.setId(JdbcSupport.generatedId(ps));
                return run;
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal membuat run payroll baru.", ex);
            }
        }
        try (Connection conn = dataSource.getConnection()) {
            return updateRun(conn, run);
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui run payroll.", ex);
        }
    }

    @Override
    public PayrollRun saveCalculatedRun(PayrollRun run, List<PayrollItem> items) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                PayrollRun updated = updateRun(conn, run);
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM payroll_items WHERE run_id = ?")) {
                    del.setInt(1, updated.getId());
                    del.executeUpdate();
                }
                String itemSql = """
                        INSERT INTO payroll_items
                        (run_id, employee_id, employee_no, employee_name, department_name, position_title,
                         ptkp_status, has_npwp, bank_name, bank_account_no, bank_account_holder,
                         basic_salary, gross_income, total_deductions, pph21, net_pay, employer_cost, tax_method)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                String lineSql = """
                        INSERT INTO payroll_lines (item_id, kind, code, label, amount, taxable)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement itemPs = conn.prepareStatement(itemSql, Statement.RETURN_GENERATED_KEYS);
                     PreparedStatement linePs = conn.prepareStatement(lineSql)) {
                    for (PayrollItem item : items) {
                        itemPs.setInt(1, updated.getId());
                        itemPs.setInt(2, item.getEmployeeId());
                        itemPs.setString(3, item.getEmployeeNo());
                        itemPs.setString(4, item.getEmployeeName());
                        itemPs.setString(5, item.getDepartmentName());
                        itemPs.setString(6, item.getPositionTitle());
                        itemPs.setString(7, item.getPtkpStatus().name());
                        itemPs.setBoolean(8, item.isHasNpwp());
                        itemPs.setString(9, item.getBankName());
                        itemPs.setString(10, cipher.encrypt(item.getBankAccountNo()));
                        itemPs.setString(11, item.getBankAccountHolder());
                        itemPs.setLong(12, item.getBasicSalary());
                        itemPs.setLong(13, item.getGrossIncome());
                        itemPs.setLong(14, item.getTotalDeductions());
                        itemPs.setLong(15, item.getPph21());
                        itemPs.setLong(16, item.getNetPay());
                        itemPs.setLong(17, item.getEmployerCost());
                        itemPs.setString(18, item.getTaxMethod().name());
                        itemPs.executeUpdate();
                        int itemId = JdbcSupport.generatedId(itemPs);
                        for (PayrollLine line : item.getLines()) {
                            linePs.setInt(1, itemId);
                            linePs.setString(2, line.kind().name());
                            linePs.setString(3, line.code().name());
                            linePs.setString(4, line.label());
                            linePs.setLong(5, line.amount());
                            linePs.setBoolean(6, line.taxable());
                            linePs.addBatch();
                        }
                    }
                    linePs.executeBatch();
                }
                conn.commit();
                return updated;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan hasil perhitungan payroll.", ex);
        }
    }

    @Override
    public Optional<PayrollRun> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM payroll_runs WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRun(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil run payroll.", ex);
        }
    }

    @Override
    public Optional<PayrollRun> findByPeriod(int year, int month) {
        String sql = "SELECT * FROM payroll_runs WHERE period_year = ? AND period_month = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRun(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari run berdasarkan periode.", ex);
        }
    }

    @Override
    public List<PayrollRun> findAll() {
        String sql = "SELECT * FROM payroll_runs ORDER BY period_year DESC, period_month DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<PayrollRun> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRun(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar run payroll.", ex);
        }
    }

    @Override
    public List<PayrollRun> findBy(Predicate<PayrollRun> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM payroll_runs WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus run payroll.", ex);
        }
    }

    @Override
    public List<PayrollItem> findItemsByRunId(int runId) {
        String itemSql = "SELECT * FROM payroll_items WHERE run_id = ? ORDER BY employee_no";
        String lineSql = """
                SELECT pl.* FROM payroll_lines pl
                JOIN payroll_items pi ON pl.item_id = pi.id
                WHERE pi.run_id = ?
                ORDER BY pl.id
                """;
        try (Connection conn = dataSource.getConnection()) {
            Map<Integer, List<PayrollLine>> lineMap = loadLines(conn, lineSql, runId);
            List<PayrollItem> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(itemSql)) {
                ps.setInt(1, runId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int itemId = rs.getInt("id");
                        items.add(mapItem(rs, lineMap.getOrDefault(itemId, List.of())));
                    }
                }
            }
            return items;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil item slip payroll.", ex);
        }
    }

    @Override
    public Optional<PayrollItem> findItemById(int itemId) {
        String itemSql = "SELECT * FROM payroll_items WHERE id = ?";
        String lineSql = "SELECT * FROM payroll_lines WHERE item_id = ? ORDER BY id";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(itemSql)) {
            ps.setInt(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(mapItem(rs, loadLines(conn, lineSql, itemId).getOrDefault(itemId, List.of())))
                        : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil detail slip gaji.", ex);
        }
    }

    @Override
    public List<PayrollItem> findPaidItemsByEmployeeId(int employeeId) {
        String itemSql = """
                SELECT pi.* FROM payroll_items pi
                JOIN payroll_runs pr ON pi.run_id = pr.id
                WHERE pi.employee_id = ? AND pr.status = 'PAID'
                ORDER BY pr.period_year DESC, pr.period_month DESC
                """;
        String lineSql = """
                SELECT pl.* FROM payroll_lines pl
                JOIN payroll_items pi ON pl.item_id = pi.id
                JOIN payroll_runs pr ON pi.run_id = pr.id
                WHERE pi.employee_id = ? AND pr.status = 'PAID'
                ORDER BY pl.id
                """;
        try (Connection conn = dataSource.getConnection()) {
            Map<Integer, List<PayrollLine>> lineMap = loadLines(conn, lineSql, employeeId);
            List<PayrollItem> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(itemSql)) {
                ps.setInt(1, employeeId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int itemId = rs.getInt("id");
                        items.add(mapItem(rs, lineMap.getOrDefault(itemId, List.of())));
                    }
                }
            }
            return items;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil slip gaji karyawan.", ex);
        }
    }

    @Override
    public YtdFigures findYtd(int employeeId, int year, int beforeMonth) {
        String pphSql = """
                SELECT COALESCE(SUM(pi.pph21), 0)
                FROM payroll_items pi
                JOIN payroll_runs pr ON pi.run_id = pr.id
                WHERE pi.employee_id = ?
                  AND pr.period_year = ?
                  AND pr.period_month < ?
                  AND pr.status IN ('APPROVED', 'PAID')
                """;
        String lineSql = """
                SELECT pl.kind, pl.code, pl.amount, pl.taxable
                FROM payroll_lines pl
                JOIN payroll_items pi ON pl.item_id = pi.id
                JOIN payroll_runs pr ON pi.run_id = pr.id
                WHERE pi.employee_id = ?
                  AND pr.period_year = ?
                  AND pr.period_month < ?
                  AND pr.status IN ('APPROVED', 'PAID')
                """;
        try (Connection conn = dataSource.getConnection()) {
            long pphPaid;
            try (PreparedStatement ps = conn.prepareStatement(pphSql)) {
                ps.setInt(1, employeeId);
                ps.setInt(2, year);
                ps.setInt(3, beforeMonth);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    pphPaid = rs.getLong(1);
                }
            }
            long taxableGross = 0L;
            long empJhtJp = 0L;
            try (PreparedStatement ps = conn.prepareStatement(lineSql)) {
                ps.setInt(1, employeeId);
                ps.setInt(2, year);
                ps.setInt(3, beforeMonth);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LineKind kind = LineKind.valueOf(rs.getString("kind"));
                        LineCode code = LineCode.valueOf(rs.getString("code"));
                        long amount = rs.getLong("amount");
                        boolean taxable = rs.getBoolean("taxable");
                        if ((kind == LineKind.EARNING || kind == LineKind.EMPLOYER_CONTRIBUTION) && taxable) {
                            taxableGross += amount;
                        } else if (code == LineCode.ABSENCE) {
                            taxableGross -= amount;
                        } else if (code == LineCode.BPJS_JHT_EMP || code == LineCode.BPJS_JP_EMP) {
                            empJhtJp += amount;
                        }
                    }
                }
            }
            return new YtdFigures(0, taxableGross, empJhtJp, pphPaid);
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil akumulasi pajak tahun berjalan.", ex);
        }
    }

    @Override
    public Optional<PayrollRun> findLastApprovedOrPaidRun() {
        String sql = """
                SELECT * FROM payroll_runs
                WHERE status IN ('APPROVED', 'PAID')
                ORDER BY period_year DESC, period_month DESC LIMIT 1
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(mapRun(rs)) : Optional.empty();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memeriksa run terakhir yang terkunci.", ex);
        }
    }

    private PayrollRun updateRun(Connection conn, PayrollRun run) throws SQLException {
        String sql = """
                UPDATE payroll_runs
                SET status = ?, working_days = ?, calculated_by = ?, calculated_at = ?,
                    approved_by = ?, approved_at = ?, paid_by = ?, paid_at = ?,
                    reject_reason = ?, rules_effective_date = ?,
                    total_gross = ?, total_deductions = ?, total_net = ?, total_pph21 = ?, total_employer_cost = ?,
                    version = version + 1
                WHERE id = ? AND version = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, run.getStatus().name());
            ps.setInt(2, run.getWorkingDays());
            JdbcSupport.setNullableInt(ps, 3, run.getCalculatedBy());
            ps.setTimestamp(4, JdbcSupport.toTimestamp(run.getCalculatedAt()));
            JdbcSupport.setNullableInt(ps, 5, run.getApprovedBy());
            ps.setTimestamp(6, JdbcSupport.toTimestamp(run.getApprovedAt()));
            JdbcSupport.setNullableInt(ps, 7, run.getPaidBy());
            ps.setTimestamp(8, JdbcSupport.toTimestamp(run.getPaidAt()));
            ps.setString(9, run.getRejectReason());
            ps.setDate(10, JdbcSupport.toDate(run.getRulesEffectiveDate()));
            ps.setLong(11, run.getTotalGross());
            ps.setLong(12, run.getTotalDeductions());
            ps.setLong(13, run.getTotalNet());
            ps.setLong(14, run.getTotalPph21());
            ps.setLong(15, run.getTotalEmployerCost());
            ps.setInt(16, run.getId());
            ps.setInt(17, run.getVersion());
            if (ps.executeUpdate() == 0) {
                throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
            }
            run.incrementVersion();
            return run;
        }
    }

    private static Map<Integer, List<PayrollLine>> loadLines(Connection conn, String sql, int param) throws SQLException {
        Map<Integer, List<PayrollLine>> map = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int itemId = rs.getInt("item_id");
                    map.computeIfAbsent(itemId, k -> new ArrayList<>()).add(new PayrollLine(
                            rs.getInt("id"),
                            itemId,
                            LineKind.valueOf(rs.getString("kind")),
                            LineCode.valueOf(rs.getString("code")),
                            rs.getString("label"),
                            rs.getLong("amount"),
                            rs.getBoolean("taxable")
                    ));
                }
            }
        }
        return map;
    }

    private static PayrollRun mapRun(ResultSet rs) throws SQLException {
        return new PayrollRun(
                rs.getInt("id"),
                rs.getInt("period_year"),
                rs.getInt("period_month"),
                RunStatus.valueOf(rs.getString("status")),
                rs.getInt("working_days"),
                rs.getInt("created_by"),
                JdbcSupport.getNullableInt(rs, "calculated_by"),
                JdbcSupport.toLocalDateTime(rs.getTimestamp("calculated_at")),
                JdbcSupport.getNullableInt(rs, "approved_by"),
                JdbcSupport.toLocalDateTime(rs.getTimestamp("approved_at")),
                JdbcSupport.getNullableInt(rs, "paid_by"),
                JdbcSupport.toLocalDateTime(rs.getTimestamp("paid_at")),
                rs.getString("reject_reason"),
                JdbcSupport.toLocalDate(rs.getDate("rules_effective_date")),
                rs.getLong("total_gross"),
                rs.getLong("total_deductions"),
                rs.getLong("total_net"),
                rs.getLong("total_pph21"),
                rs.getLong("total_employer_cost"),
                rs.getInt("version"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private PayrollItem mapItem(ResultSet rs, List<PayrollLine> lines) throws SQLException {
        return new PayrollItem(
                rs.getInt("id"),
                rs.getInt("run_id"),
                rs.getInt("employee_id"),
                rs.getString("employee_no"),
                rs.getString("employee_name"),
                rs.getString("department_name"),
                rs.getString("position_title"),
                PtkpStatus.valueOf(rs.getString("ptkp_status")),
                rs.getBoolean("has_npwp"),
                rs.getString("bank_name"),
                cipher.decrypt(rs.getString("bank_account_no")),
                rs.getString("bank_account_holder"),
                rs.getLong("basic_salary"),
                rs.getLong("gross_income"),
                rs.getLong("total_deductions"),
                rs.getLong("pph21"),
                rs.getLong("net_pay"),
                rs.getLong("employer_cost"),
                TaxMethod.valueOf(rs.getString("tax_method")),
                lines
        );
    }
}
