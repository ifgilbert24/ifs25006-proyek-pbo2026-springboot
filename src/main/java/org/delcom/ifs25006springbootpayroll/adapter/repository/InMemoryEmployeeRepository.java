package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;
import org.delcom.ifs25006springbootpayroll.domain.entity.SalaryRecord;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Implementasi repositori karyawan, riwayat gaji, dan tunjangan dalam memori.
 */
public class InMemoryEmployeeRepository extends InMemoryRepository<Employee> implements IEmployeeRepository {

    private final AtomicInteger empNoSeq = new AtomicInteger(0);
    private final AtomicInteger salSeq = new AtomicInteger(0);
    private final AtomicInteger allowSeq = new AtomicInteger(0);
    private final Map<Integer, List<SalaryRecord>> salaries = new LinkedHashMap<>();
    private final Map<Integer, List<EmployeeAllowance>> allowances = new LinkedHashMap<>();

    @Override
    protected int getId(Employee entity) {
        return entity.getId();
    }

    @Override
    protected void setId(Employee entity, int id) {
        entity.setId(id);
    }

    @Override
    public synchronized Employee save(Employee entity) {
        if (entity.getId() > 0) {
            Employee existing = findById(entity.getId()).orElse(null);
            if (existing != null && existing.getVersion() != entity.getVersion()) {
                throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
            }
            entity.incrementVersion();
        }
        return super.save(entity);
    }

    @Override
    public Optional<Employee> findByUserId(int userId) {
        return findBy(e -> userId == (e.getUserId() == null ? -1 : e.getUserId())).stream().findFirst();
    }

    @Override
    public synchronized List<Employee> search(EmployeeFilter filter, int offset, int limit) {
        return filtered(filter).stream()
                .sorted(Comparator.comparing(Employee::getEmployeeNo))
                .skip(offset)
                .limit(limit)
                .toList();
    }

    @Override
    public synchronized long count(EmployeeFilter filter) {
        return filtered(filter).size();
    }

    @Override
    public synchronized Employee createWithInitialSalary(
            Employee employee,
            SalaryRecord initialSalary,
            List<EmployeeAllowance> initialAllowances
    ) {
        Employee saved = super.save(employee);
        SalaryRecord sal = new SalaryRecord(
                salSeq.incrementAndGet(),
                saved.getId(),
                initialSalary.getEffectiveFrom(),
                initialSalary.getBasicSalary(),
                initialSalary.getReason(),
                initialSalary.getCreatedBy(),
                initialSalary.getCreatedAt()
        );
        salaries.computeIfAbsent(saved.getId(), k -> new ArrayList<>()).add(sal);
        replaceAllowances(saved.getId(), initialAllowances);
        return saved;
    }

    @Override
    public String nextEmployeeNo() {
        return String.format("EMP-%04d", empNoSeq.incrementAndGet());
    }

    @Override
    public synchronized SalaryRecord saveSalaryRecord(SalaryRecord record) {
        List<SalaryRecord> list = salaries.computeIfAbsent(record.getEmployeeId(), k -> new ArrayList<>());
        boolean duplicateDate = list.stream().anyMatch(s -> s.getEffectiveFrom().equals(record.getEffectiveFrom()));
        if (duplicateDate) {
            throw new ConflictException("Gaji untuk tanggal efektif ini sudah ada.");
        }
        if (record.getId() <= 0) {
            record.setId(salSeq.incrementAndGet());
        }
        list.add(record);
        return record;
    }

    @Override
    public synchronized List<SalaryRecord> findSalaryHistory(int employeeId) {
        return salaries.getOrDefault(employeeId, List.of()).stream()
                .sorted(Comparator.comparing(SalaryRecord::getEffectiveFrom).reversed())
                .toList();
    }

    @Override
    public synchronized Optional<SalaryRecord> findEffectiveSalary(int employeeId, LocalDate periodEnd) {
        return salaries.getOrDefault(employeeId, List.of()).stream()
                .filter(s -> !s.getEffectiveFrom().isAfter(periodEnd))
                .max(Comparator.comparing(SalaryRecord::getEffectiveFrom));
    }

    @Override
    public synchronized List<EmployeeAllowance> findAllowances(int employeeId) {
        return List.copyOf(allowances.getOrDefault(employeeId, List.of()));
    }

    @Override
    public synchronized void replaceAllowances(int employeeId, List<EmployeeAllowance> items) {
        List<EmployeeAllowance> stored = new ArrayList<>();
        for (EmployeeAllowance item : items) {
            stored.add(new EmployeeAllowance(
                    allowSeq.incrementAndGet(),
                    employeeId,
                    item.getName(),
                    item.getKind(),
                    item.getAmount(),
                    item.isTaxable()
            ));
        }
        allowances.put(employeeId, stored);
    }

    private List<Employee> filtered(EmployeeFilter filter) {
        if (filter == null) {
            return findAll();
        }
        String q = filter.query() == null ? "" : filter.query().trim().toLowerCase(Locale.ROOT);
        return findBy(e -> (q.isEmpty()
                || e.getFullName().toLowerCase(Locale.ROOT).contains(q)
                || e.getEmployeeNo().toLowerCase(Locale.ROOT).contains(q))
                && (filter.departmentId() == null || e.getDepartmentId() == filter.departmentId())
                && (filter.status() == null || e.getStatus() == filter.status()));
    }
}
