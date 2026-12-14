package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

/**
 * Komponen tunjangan yang melekat pada karyawan.
 */
public class EmployeeAllowance {

    private int id;
    private final int employeeId;
    private final String name;
    private final AllowanceKind kind;
    private final long amount;
    private final boolean taxable;

    public EmployeeAllowance(
            int id,
            int employeeId,
            String name,
            AllowanceKind kind,
            long amount,
            boolean taxable
    ) {
        if (name == null || name.trim().isEmpty() || name.trim().length() > 80) {
            throw new ValidationException("Nama tunjangan wajib 1 sampai 80 karakter.");
        }
        if (amount < 0) {
            throw new ValidationException("Nominal tunjangan tidak boleh negatif.");
        }
        this.id = id;
        this.employeeId = employeeId;
        this.name = name.trim();
        this.kind = kind;
        this.amount = amount;
        this.taxable = taxable;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public String getName() {
        return name;
    }

    public AllowanceKind getKind() {
        return kind;
    }

    public long getAmount() {
        return amount;
    }

    public boolean isTaxable() {
        return taxable;
    }
}
