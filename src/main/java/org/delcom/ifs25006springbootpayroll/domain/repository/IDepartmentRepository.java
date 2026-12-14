package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Department;

import java.util.Optional;

/**
 * Kontrak repositori departemen.
 */
public interface IDepartmentRepository extends IRepository<Department, Integer> {

    Optional<Department> findByNameIgnoreCase(String name);

    long countEmployees(int departmentId);
}
