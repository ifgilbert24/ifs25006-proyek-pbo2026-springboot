package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAttendanceRepository;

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
 * Implementasi JDBC repositori absensi bulanan.
 */
public class JdbcAttendanceRepository implements IAttendanceRepository {

    private final DataSource dataSource;

    public JdbcAttendanceRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public AttendanceRecord save(AttendanceRecord record) {
        if (record.getId() <= 0) {
            String sql = """
                    INSERT INTO attendance_records
                    (employee_id, period_year, period_month, present_days, sick_days, leave_days,
                     absent_days, overtime_weekday_hours, overtime_restday_hours)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, record.getEmployeeId());
                ps.setInt(2, record.getPeriodYear());
                ps.setInt(3, record.getPeriodMonth());
                ps.setInt(4, record.getPresentDays());
                ps.setInt(5, record.getSickDays());
                ps.setInt(6, record.getLeaveDays());
                ps.setInt(7, record.getAbsentDays());
                ps.setBigDecimal(8, record.getOvertimeWeekdayHours());
                ps.setBigDecimal(9, record.getOvertimeRestdayHours());
                ps.executeUpdate();
                record.setId(JdbcSupport.generatedId(ps));
                return record;
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal menyimpan absensi.", ex);
            }
        }
        String sql = """
                UPDATE attendance_records
                SET present_days = ?, sick_days = ?, leave_days = ?, absent_days = ?,
                    overtime_weekday_hours = ?, overtime_restday_hours = ?
                WHERE id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, record.getPresentDays());
            ps.setInt(2, record.getSickDays());
            ps.setInt(3, record.getLeaveDays());
            ps.setInt(4, record.getAbsentDays());
            ps.setBigDecimal(5, record.getOvertimeWeekdayHours());
            ps.setBigDecimal(6, record.getOvertimeRestdayHours());
            ps.setInt(7, record.getId());
            ps.executeUpdate();
            return record;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui absensi.", ex);
        }
    }

    @Override
    public Optional<AttendanceRecord> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM attendance_records WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil data absensi.", ex);
        }
    }

    @Override
    public Optional<AttendanceRecord> findByEmployeeAndPeriod(int employeeId, int year, int month) {
        String sql = "SELECT * FROM attendance_records WHERE employee_id = ? AND period_year = ? AND period_month = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            ps.setInt(2, year);
            ps.setInt(3, month);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil absensi karyawan.", ex);
        }
    }

    @Override
    public List<AttendanceRecord> findByPeriod(int year, int month) {
        String sql = "SELECT * FROM attendance_records WHERE period_year = ? AND period_month = ? ORDER BY employee_id";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            try (ResultSet rs = ps.executeQuery()) {
                List<AttendanceRecord> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar absensi periode.", ex);
        }
    }

    @Override
    public List<AttendanceRecord> findAll() {
        String sql = "SELECT * FROM attendance_records ORDER BY period_year DESC, period_month DESC, employee_id";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<AttendanceRecord> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil seluruh data absensi.", ex);
        }
    }

    @Override
    public List<AttendanceRecord> findBy(Predicate<AttendanceRecord> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM attendance_records WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus absensi.", ex);
        }
    }

    private static AttendanceRecord mapRow(ResultSet rs) throws SQLException {
        return new AttendanceRecord(
                rs.getInt("id"),
                rs.getInt("employee_id"),
                rs.getInt("period_year"),
                rs.getInt("period_month"),
                rs.getInt("present_days"),
                rs.getInt("sick_days"),
                rs.getInt("leave_days"),
                rs.getInt("absent_days"),
                rs.getBigDecimal("overtime_weekday_hours"),
                rs.getBigDecimal("overtime_restday_hours")
        );
    }
}
