package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;

import java.util.List;

/**
 * Kontrak repositori penyesuaian gaji bulanan.
 */
public interface IAdjustmentRepository extends IRepository<Adjustment, Integer> {

    List<Adjustment> findByPeriod(int year, int month);

    List<Adjustment> findByEmployeeAndPeriod(int employeeId, int year, int month);
}
