package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;

import java.util.List;
import java.util.Optional;

/**
 * Kontrak repositori absensi bulanan.
 */
public interface IAttendanceRepository extends IRepository<AttendanceRecord, Integer> {

    Optional<AttendanceRecord> findByEmployeeAndPeriod(int employeeId, int year, int month);

    List<AttendanceRecord> findByPeriod(int year, int month);
}
