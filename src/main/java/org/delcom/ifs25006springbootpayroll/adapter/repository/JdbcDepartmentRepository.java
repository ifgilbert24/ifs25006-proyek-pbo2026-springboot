package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.repository.IDepartmentRepository;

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
 * Implementasi JDBC repositori departemen.
 */
public class JdbcDepartmentRepository implements IDepartmentRepository {

    private final DataSource dataSource;

    public JdbcDepartmentRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Department save(Department department) {
        if (department.getId() <= 0) {
            String sql = "INSERT INTO departments (name) VALUES (?)";
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, department.getName());
                ps.executeUpdate();
                department.setId(JdbcSupport.generatedId(ps));
                return department;
            } catch (SQLException ex) {
                throw new IllegalStateException("Gagal menyimpan departemen baru.", ex);
            }
        }
        String sql = "UPDATE departments SET name = ? WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, department.getName());
            ps.setInt(2, department.getId());
            ps.executeUpdate();
            return department;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui departemen.", ex);
        }
    }

    @Override
    public Optional<Department> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT id, name FROM departments WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(new Department(rs.getInt("id"), rs.getString("name"))) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil departemen.", ex);
        }
    }

    @Override
    public Optional<Department> findByNameIgnoreCase(String name) {
        String sql = "SELECT id, name FROM departments WHERE LOWER(name) = LOWER(?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(new Department(rs.getInt("id"), rs.getString("name"))) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mencari nama departemen.", ex);
        }
    }

    @Override
    public long countEmployees(int departmentId) {
        String sql = "SELECT COUNT(*) FROM employees WHERE department_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghitung karyawan di departemen.", ex);
        }
    }

    @Override
    public List<Department> findAll() {
        String sql = "SELECT id, name FROM departments ORDER BY name";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Department> list = new ArrayList<>();
            while (rs.next()) {
                list.add(new Department(rs.getInt("id"), rs.getString("name")));
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengambil daftar departemen.", ex);
        }
    }

    @Override
    public List<Department> findBy(Predicate<Department> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM departments WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus departemen.", ex);
        }
    }
}
