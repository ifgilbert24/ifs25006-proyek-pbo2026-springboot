package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.Adjustment;
import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeAllowance;

import java.time.YearMonth;
import java.util.List;

/**
 * Masukan deterministik untuk menghitung slip gaji satu karyawan pada satu periode.
 */
public record PayrollInput(
        Employee employee,
        String departmentName,
        long basicSalary,
        List<EmployeeAllowance> allowances,
        AttendanceRecord attendance,
        List<Adjustment> adjustments,
        YearMonth period,
        int workingDays,
        YtdFigures ytd,
        boolean isLastTaxPeriod
) {
}
