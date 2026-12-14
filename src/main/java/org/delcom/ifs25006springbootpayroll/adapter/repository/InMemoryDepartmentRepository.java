package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.repository.IDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;

import java.util.Optional;

/**
 * Implementasi repositori departemen dalam memori.
 */
public class InMemoryDepartmentRepository extends InMemoryRepository<Department> implements IDepartmentRepository {

    private final IEmployeeRepository employeeRepository;

    public InMemoryDepartmentRepository(IEmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    @Override
    protected int getId(Department entity) {
        return entity.getId();
    }

    @Override
    protected void setId(Department entity, int id) {
        entity.setId(id);
    }

    @Override
    public Optional<Department> findByNameIgnoreCase(String name) {
        String target = name.trim();
        return findBy(d -> d.getName().equalsIgnoreCase(target)).stream().findFirst();
    }

    @Override
    public long countEmployees(int departmentId) {
        return employeeRepository.findBy(e -> e.getDepartmentId() == departmentId).size();
    }
}
