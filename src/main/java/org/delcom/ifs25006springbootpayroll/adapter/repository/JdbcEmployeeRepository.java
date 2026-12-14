package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AllowanceKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.port.IFieldCipher;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Implementasi JDBC repositori karyawan dengan enkripsi kolom sensitif, optimistic locking, dan transaksi atomik.
 */
public class JdbcEmployeeRepository implements IEmployeeRepository {

    private final DataSource dataSource;
    private final IFieldCipher cipher;

    public JdbcEmployeeRepository(DataSource dataSource, IFieldCipher cipher) {
        this.dataSource = dataSource;
        this.cipher = cipher;
    }

    @Override
    public Employee save(Employee emp) {
        if (emp.getId() <= 0) {
            try (Connection conn = dataSource.getConnection()) {
                return insertEmployee(conn, emp);
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal menyimpan karyawan baru.", ex);
            }
        }
        String sql = """
                UPDATE employees
                SET user_id = ?, full_name = ?, department_id = ?, position_title = ?,
                    employment_type = ?, join_date = ?, end_date = ?, status = ?, ptkp_status = ?,
                    has_npwp = ?, npwp = ?, nik = ?, bank_name = ?, bank_account_no = ?,
                    bank_account_holder = ?, bpjs_kesehatan = ?, bpjs_jht = ?, bpjs_jp = ?,
                    jkk_risk_class = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND version = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            JdbcSupport.setNullableInt(ps, 1, emp.getUserId());
            ps.setString(2, emp.getFullName());
            ps.setInt(3, emp.getDepartmentId());
            ps.setString(4, emp.getPositionTitle());
            ps.setString(5, emp.getEmploymentType().name());
            ps.setDate(6, Date.valueOf(emp.getJoinDate()));
            ps.setDate(7, JdbcSupport.toDate(emp.getEndDate()));
            ps.setString(8, emp.getStatus().name());
            ps.setString(9, emp.getPtkpStatus().name());
            ps.setBoolean(10, emp.isHasNpwp());
            ps.setString(11, cipher.encrypt(emp.getNpwp()));
            ps.setString(12, cipher.encrypt(emp.getNik()));
            ps.setString(13, emp.getBankName());
            ps.setString(14, cipher.encrypt(emp.getBankAccountNo()));
            ps.setString(15, emp.getBankAccountHolder());
            ps.setBoolean(16, emp.isBpjsKesehatan());
            ps.setBoolean(17, emp.isBpjsJht());
            ps.setBoolean(18, emp.isBpjsJp());
            ps.setInt(19, emp.getJkkRiskClass());
            ps.setTimestamp(20, JdbcSupport.toTimestamp(emp.getUpdatedAt()));
            ps.setInt(21, emp.getId());
            ps.setInt(22, emp.getVersion());
            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
            }
            emp.incrementVersion();
            return emp;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui data karyawan.", ex);
        }
    }

    @Override
    public Employee createWithInitialSalary(
            Employee employee,
            SalaryRecord initialSalary,
            List<EmployeeAllowance> allowances
    ) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Employee saved = insertEmployee(conn, employee);
                insertSalary(conn, saved.getId(), initialSalary);
                insertAllowances(conn, saved.getId(), allowances);
                conn.commit();
                return saved;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan karyawan beserta gaji awal.", ex);
        }
    }

    @Override
    public Optional<Employee> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM employees WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapEmployee(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil detail karyawan.", ex);
        }
    }

    @Override
    public Optional<Employee> findByUserId(int userId) {
        String sql = "SELECT * FROM employees WHERE user_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapEmployee(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari karyawan berdasarkan akun.", ex);
        }
    }

    @Override
    public List<Employee> search(EmployeeFilter filter, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT * FROM employees WHERE 1=1");
        List<Object> params = new ArrayList<>();
        appendFilter(filter, sql, params);
        sql.append(" ORDER BY employee_no LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<Employee> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapEmployee(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari daftar karyawan.", ex);
        }
    }

    @Override
    public long count(EmployeeFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM employees WHERE 1=1");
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
            throw new IllegalStateException("Gagal menghitung jumlah karyawan.", ex);
        }
    }

    @Override
    public String nextEmployeeNo() {
        String sql = "SELECT employee_no FROM employees";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int max = 0;
            while (rs.next()) {
                max = Math.max(max, Integer.parseInt(rs.getString(1).substring(4)));
            }
            return String.format("EMP-%04d", max + 1);
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membuat nomor karyawan baru.", ex);
        }
    }

    @Override
    public SalaryRecord saveSalaryRecord(SalaryRecord record) {
        try (Connection conn = dataSource.getConnection()) {
            return insertSalary(conn, record.getEmployeeId(), record);
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan riwayat gaji.", ex);
        }
    }

    @Override
    public List<SalaryRecord> findSalaryHistory(int employeeId) {
        String sql = "SELECT * FROM salary_history WHERE employee_id = ? ORDER BY effective_from DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                List<SalaryRecord> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapSalary(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil riwayat gaji.", ex);
        }
    }

    @Override
    public Optional<SalaryRecord> findEffectiveSalary(int employeeId, LocalDate periodEnd) {
        String sql = """
                SELECT * FROM salary_history
                WHERE employee_id = ? AND effective_from <= ?
                ORDER BY effective_from DESC LIMIT 1
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setDate(2, Date.valueOf(periodEnd));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapSalary(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil gaji pokok berlaku.", ex);
        }
    }

    @Override
    public List<EmployeeAllowance> findAllowances(int employeeId) {
        String sql = "SELECT * FROM employee_allowances WHERE employee_id = ? ORDER BY id";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                List<EmployeeAllowance> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new EmployeeAllowance(
                            rs.getInt("id"),
                            rs.getInt("employee_id"),
                            rs.getString("name"),
                            AllowanceKind.valueOf(rs.getString("kind")),
                            rs.getLong("amount"),
                            rs.getBoolean("taxable")
                    ));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil tunjangan karyawan.", ex);
        }
    }

    @Override
    public void replaceAllowances(int employeeId, List<EmployeeAllowance> allowances) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM employee_allowances WHERE employee_id = ?")) {
                    del.setInt(1, employeeId);
                    del.executeUpdate();
                }
                insertAllowances(conn, employeeId, allowances);
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui tunjangan karyawan.", ex);
        }
    }

    @Override
    public List<Employee> findAll() {
        String sql = "SELECT * FROM employees ORDER BY employee_no";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Employee> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapEmployee(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar seluruh karyawan.", ex);
        }
    }

    @Override
    public List<Employee> findBy(Predicate<Employee> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM employees WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus karyawan.", ex);
        }
    }

    private Employee insertEmployee(Connection conn, Employee emp) throws SQLException {
        String sql = """
                INSERT INTO employees
                (employee_no, user_id, full_name, department_id, position_title, employment_type,
                 join_date, end_date, status, ptkp_status, has_npwp, npwp, nik,
                 bank_name, bank_account_no, bank_account_holder, bpjs_kesehatan, bpjs_jht, bpjs_jp,
                 jkk_risk_class, version, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, emp.getEmployeeNo());
            JdbcSupport.setNullableInt(ps, 2, emp.getUserId());
            ps.setString(3, emp.getFullName());
            ps.setInt(4, emp.getDepartmentId());
            ps.setString(5, emp.getPositionTitle());
            ps.setString(6, emp.getEmploymentType().name());
            ps.setDate(7, Date.valueOf(emp.getJoinDate()));
            ps.setDate(8, JdbcSupport.toDate(emp.getEndDate()));
            ps.setString(9, emp.getStatus().name());
            ps.setString(10, emp.getPtkpStatus().name());
            ps.setBoolean(11, emp.isHasNpwp());
            ps.setString(12, cipher.encrypt(emp.getNpwp()));
            ps.setString(13, cipher.encrypt(emp.getNik()));
            ps.setString(14, emp.getBankName());
            ps.setString(15, cipher.encrypt(emp.getBankAccountNo()));
            ps.setString(16, emp.getBankAccountHolder());
            ps.setBoolean(17, emp.isBpjsKesehatan());
            ps.setBoolean(18, emp.isBpjsJht());
            ps.setBoolean(19, emp.isBpjsJp());
            ps.setInt(20, emp.getJkkRiskClass());
            ps.setInt(21, emp.getVersion());
            ps.setTimestamp(22, JdbcSupport.toTimestamp(emp.getCreatedAt()));
            ps.setTimestamp(23, JdbcSupport.toTimestamp(emp.getUpdatedAt()));
            ps.executeUpdate();
            emp.setId(JdbcSupport.generatedId(ps));
            return emp;
        }
    }

    private SalaryRecord insertSalary(Connection conn, int employeeId, SalaryRecord record) throws SQLException {
        String sql = """
                INSERT INTO salary_history (employee_id, effective_from, basic_salary, reason, created_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, employeeId);
            ps.setDate(2, Date.valueOf(record.getEffectiveFrom()));
            ps.setLong(3, record.getBasicSalary());
            ps.setString(4, record.getReason());
            ps.setInt(5, record.getCreatedBy());
            ps.setTimestamp(6, JdbcSupport.toTimestamp(record.getCreatedAt()));
            ps.executeUpdate();
            record.setId(JdbcSupport.generatedId(ps));
            return record;
        }
    }

    private void insertAllowances(Connection conn, int employeeId, List<EmployeeAllowance> allowances) throws SQLException {
        if (allowances.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO employee_allowances (employee_id, name, kind, amount, taxable) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (EmployeeAllowance item : allowances) {
                ps.setInt(1, employeeId);
                ps.setString(2, item.getName());
                ps.setString(3, item.getKind().name());
                ps.setLong(4, item.getAmount());
                ps.setBoolean(5, item.isTaxable());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void appendFilter(EmployeeFilter filter, StringBuilder sql, List<Object> params) {
        if (filter == null) {
            return;
        }
        if (filter.query() != null && !filter.query().trim().isEmpty()) {
            String pattern = "%" + filter.query().trim() + "%";
            sql.append(" AND (LOWER(full_name) LIKE LOWER(?) OR LOWER(employee_no) LIKE LOWER(?))");
            params.add(pattern);
            params.add(pattern);
        }
        if (filter.departmentId() != null) {
            sql.append(" AND department_id = ?");
            params.add(filter.departmentId());
        }
        if (filter.status() != null) {
            sql.append(" AND status = ?");
            params.add(filter.status().name());
        }
    }

    private static void bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private Employee mapEmployee(ResultSet rs) throws SQLException {
        return new Employee(
                rs.getInt("id"),
                rs.getString("employee_no"),
                JdbcSupport.getNullableInt(rs, "user_id"),
                rs.getString("full_name"),
                rs.getInt("department_id"),
                rs.getString("position_title"),
                EmploymentType.valueOf(rs.getString("employment_type")),
                rs.getDate("join_date").toLocalDate(),
                JdbcSupport.toLocalDate(rs.getDate("end_date")),
                EmployeeStatus.valueOf(rs.getString("status")),
                PtkpStatus.valueOf(rs.getString("ptkp_status")),
                rs.getBoolean("has_npwp"),
                cipher.decrypt(rs.getString("npwp")),
                cipher.decrypt(rs.getString("nik")),
                rs.getString("bank_name"),
                cipher.decrypt(rs.getString("bank_account_no")),
                rs.getString("bank_account_holder"),
                rs.getBoolean("bpjs_kesehatan"),
                rs.getBoolean("bpjs_jht"),
                rs.getBoolean("bpjs_jp"),
                rs.getInt("jkk_risk_class"),
                rs.getInt("version"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private static SalaryRecord mapSalary(ResultSet rs) throws SQLException {
        return new SalaryRecord(
                rs.getInt("id"),
                rs.getInt("employee_id"),
                rs.getDate("effective_from").toLocalDate(),
                rs.getLong("basic_salary"),
                rs.getString("reason"),
                rs.getInt("created_by"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
