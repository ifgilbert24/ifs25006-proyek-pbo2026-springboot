package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Baris rekapitulasi iuran BPJS Kesehatan dan Ketenagakerjaan per karyawan.
 */
public record BpjsRecapRow(
        String employeeNo,
        String employeeName,
        long kesEmp,
        long kesEr,
        long jhtEmp,
        long jhtEr,
        long jpEmp,
        long jpEr,
        long jkkEr,
        long jkmEr
) {
    public long totalEmployee() {
        return kesEmp + jhtEmp + jpEmp;
    }

    public long totalEmployer() {
        return kesEr + jhtEr + jpEr + jkkEr + jkmEr;
    }
}
