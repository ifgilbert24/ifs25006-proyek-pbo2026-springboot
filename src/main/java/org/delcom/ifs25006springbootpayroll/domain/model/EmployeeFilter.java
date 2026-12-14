package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;

/**
 * Kriteria pencarian dan filter daftar karyawan pada server-side grid.
 */
public record EmployeeFilter(
        String query,
        Integer departmentId,
        EmployeeStatus status
) {
}
