package org.delcom.ifs25006springbootpayroll.domain.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Peran pengguna beserta pemetaan hak akses sesuai matriks keamanan PRD.
 */
public enum Role {
    ADMIN(EnumSet.of(
            Permission.MANAGE_USERS,
            Permission.CREATE_EMPLOYEE_ACCOUNT,
            Permission.MANAGE_DEPARTMENTS,
            Permission.VIEW_OWN_PAYSLIP,
            Permission.EDIT_RULES,
            Permission.VIEW_RULES,
            Permission.VIEW_AUDIT_LOG
    )),
    HR(EnumSet.of(
            Permission.CREATE_EMPLOYEE_ACCOUNT,
            Permission.MANAGE_DEPARTMENTS,
            Permission.VIEW_EMPLOYEES,
            Permission.EDIT_EMPLOYEES,
            Permission.REVEAL_SENSITIVE_FIELDS,
            Permission.MANAGE_ATTENDANCE_ADJUSTMENTS,
            Permission.MANAGE_PAYROLL_RUN,
            Permission.VIEW_PAYROLL_RESULTS,
            Permission.VIEW_OWN_PAYSLIP,
            Permission.VIEW_ANY_PAYSLIP,
            Permission.VIEW_RULES
    )),
    FINANCE(EnumSet.of(
            Permission.VIEW_EMPLOYEES,
            Permission.VIEW_PAYROLL_RESULTS,
            Permission.APPROVE_PAYROLL,
            Permission.PAY_AND_EXPORT_BANK,
            Permission.VIEW_OWN_PAYSLIP,
            Permission.VIEW_ANY_PAYSLIP,
            Permission.VIEW_RULES,
            Permission.VIEW_AUDIT_LOG
    )),
    EMPLOYEE(EnumSet.of(
            Permission.VIEW_OWN_PAYSLIP
    ));

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public boolean can(Permission permission) {
        return permissions.contains(permission);
    }
}
