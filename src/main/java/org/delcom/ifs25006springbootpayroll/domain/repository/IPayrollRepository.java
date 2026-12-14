package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;

import java.util.List;
import java.util.Optional;

/**
 * Kontrak repositori run payroll, snapshot item, dan baris rincian slip.
 */
public interface IPayrollRepository extends IRepository<PayrollRun, Integer> {

    Optional<PayrollRun> findByPeriod(int year, int month);

    PayrollRun saveCalculatedRun(PayrollRun run, List<PayrollItem> items);

    List<PayrollItem> findItemsByRunId(int runId);

    Optional<PayrollItem> findItemById(int itemId);

    List<PayrollItem> findPaidItemsByEmployeeId(int employeeId);

    YtdFigures findYtd(int employeeId, int year, int beforeMonth);

    Optional<PayrollRun> findLastApprovedOrPaidRun();
}
