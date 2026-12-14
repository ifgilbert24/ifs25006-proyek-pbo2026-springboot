package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Kontrak repositori karyawan, riwayat gaji pokok, dan tunjangan.
 */
public interface IEmployeeRepository extends IRepository<Employee, Integer> {

    Optional<Employee> findByUserId(int userId);

    List<Employee> search(EmployeeFilter filter, int offset, int limit);

    long count(EmployeeFilter filter);

    Employee createWithInitialSalary(Employee employee, SalaryRecord initialSalary, List<EmployeeAllowance> allowances);

    String nextEmployeeNo();

    SalaryRecord saveSalaryRecord(SalaryRecord record);

    List<SalaryRecord> findSalaryHistory(int employeeId);

    Optional<SalaryRecord> findEffectiveSalary(int employeeId, LocalDate periodEnd);

    List<EmployeeAllowance> findAllowances(int employeeId);

    void replaceAllowances(int employeeId, List<EmployeeAllowance> allowances);
}
