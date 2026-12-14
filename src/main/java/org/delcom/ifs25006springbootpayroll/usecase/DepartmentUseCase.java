package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IDepartmentRepository;

import java.time.Clock;
import java.util.List;

/**
 * Pengelolaan departemen beserta validasi keunikan nama dan relasi karyawan.
 */
public class DepartmentUseCase {

    private final IDepartmentRepository departmentRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public DepartmentUseCase(
            IDepartmentRepository departmentRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.departmentRepository = departmentRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<Department> listAll() {
        return departmentRepository.findAll();
    }

    public Department create(User actor, String name) {
        UseCaseGuard.require(actor, Permission.MANAGE_DEPARTMENTS);
        String clean = Department.normalizeName(name);
        if (departmentRepository.findByNameIgnoreCase(clean).isPresent()) {
            throw new ConflictException("Nama departemen sudah ada.");
        }
        Department saved = departmentRepository.save(new Department(0, clean));
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.DEPARTMENT_CREATED, "Department", String.valueOf(saved.getId()),
                "Membuat departemen " + saved.getName());
        return saved;
    }

    public Department update(User actor, int id, String name) {
        UseCaseGuard.require(actor, Permission.MANAGE_DEPARTMENTS);
        Department existing = departmentRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Departemen tidak ditemukan."));
        String clean = Department.normalizeName(name);
        departmentRepository.findByNameIgnoreCase(clean)
                .filter(other -> other.getId() != id)
                .ifPresent(other -> {
                    throw new ConflictException("Nama departemen sudah ada.");
                });
        existing.rename(clean);
        Department saved = departmentRepository.save(existing);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.DEPARTMENT_UPDATED, "Department", String.valueOf(saved.getId()),
                "Mengubah nama departemen menjadi " + saved.getName());
        return saved;
    }

    public void delete(User actor, int id) {
        UseCaseGuard.require(actor, Permission.MANAGE_DEPARTMENTS);
        Department existing = departmentRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Departemen tidak ditemukan."));
        if (departmentRepository.countEmployees(id) > 0) {
            throw new ConflictException("Departemen tidak dapat dihapus karena masih memiliki karyawan.");
        }
        departmentRepository.deleteById(id);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.DEPARTMENT_DELETED, "Department", String.valueOf(id),
                "Menghapus departemen " + existing.getName());
    }
}
