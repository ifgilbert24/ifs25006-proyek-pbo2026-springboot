package org.delcom.ifs25006springbootpayroll.domain.entity;

/**
 * Daftar izin granular yang menjadi sumber tunggal otorisasi use case dan navigasi.
 */
public enum Permission {
    MANAGE_USERS,
    CREATE_EMPLOYEE_ACCOUNT,
    MANAGE_DEPARTMENTS,
    VIEW_EMPLOYEES,
    EDIT_EMPLOYEES,
    REVEAL_SENSITIVE_FIELDS,
    MANAGE_ATTENDANCE_ADJUSTMENTS,
    MANAGE_PAYROLL_RUN,
    VIEW_PAYROLL_RESULTS,
    APPROVE_PAYROLL,
    PAY_AND_EXPORT_BANK,
    VIEW_OWN_PAYSLIP,
    VIEW_ANY_PAYSLIP,
    EDIT_RULES,
    VIEW_RULES,
    VIEW_AUDIT_LOG
}
