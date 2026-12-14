package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAdjustmentRepository;

import java.util.List;

/**
 * Implementasi repositori penyesuaian payroll dalam memori.
 */
public class InMemoryAdjustmentRepository extends InMemoryRepository<Adjustment> implements IAdjustmentRepository {

    @Override
    protected int getId(Adjustment entity) {
        return entity.getId();
    }

    @Override
    protected void setId(Adjustment entity, int id) {
        entity.setId(id);
    }

    @Override
    public List<Adjustment> findByPeriod(int year, int month) {
        return findBy(a -> a.getPeriodYear() == year && a.getPeriodMonth() == month);
    }

    @Override
    public List<Adjustment> findByEmployeeAndPeriod(int employeeId, int year, int month) {
        return findBy(a -> a.getEmployeeId() == employeeId
                && a.getPeriodYear() == year
                && a.getPeriodMonth() == month);
    }
}
