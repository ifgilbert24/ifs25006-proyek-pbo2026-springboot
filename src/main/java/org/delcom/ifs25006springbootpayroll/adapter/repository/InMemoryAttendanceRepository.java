package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAttendanceRepository;

import java.util.List;
import java.util.Optional;

/**
 * Implementasi repositori absensi bulanan dalam memori.
 */
public class InMemoryAttendanceRepository extends InMemoryRepository<AttendanceRecord> implements IAttendanceRepository {

    @Override
    protected int getId(AttendanceRecord entity) {
        return entity.getId();
    }

    @Override
    protected void setId(AttendanceRecord entity, int id) {
        entity.setId(id);
    }

    @Override
    public Optional<AttendanceRecord> findByEmployeeAndPeriod(int employeeId, int year, int month) {
        return findBy(a -> a.getEmployeeId() == employeeId
                && a.getPeriodYear() == year
                && a.getPeriodMonth() == month).stream().findFirst();
    }

    @Override
    public List<AttendanceRecord> findByPeriod(int year, int month) {
        return findBy(a -> a.getPeriodYear() == year && a.getPeriodMonth() == month);
    }
}
