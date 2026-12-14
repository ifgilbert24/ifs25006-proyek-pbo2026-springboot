package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.time.LocalDateTime;

/**
 * Penyesuaian pendapatan (bonus, THR, reimburse) atau potongan (kasbon, koreksi) per periode.
 */
public class Adjustment {

    private int id;
    private final int employeeId;
    private final int periodYear;
    private final int periodMonth;
    private AdjustmentKind kind;
    private String name;
    private long amount;
    private boolean taxable;
    private String note;
    private final int createdBy;
    private final LocalDateTime createdAt;

    public Adjustment(
            int id,
            int employeeId,
            int periodYear,
            int periodMonth,
            AdjustmentKind kind,
            String name,
            long amount,
            boolean taxable,
            String note,
            int createdBy,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.employeeId = employeeId;
        this.periodYear = periodYear;
        this.periodMonth = periodMonth;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        update(kind, name, amount, taxable, note);
    }

    public void update(AdjustmentKind kind, String name, long amount, boolean taxable, String note) {
        if (name == null || name.trim().isEmpty() || name.trim().length() > 80) {
            throw new ValidationException("Nama penyesuaian wajib 1 sampai 80 karakter.");
        }
        if (amount <= 0) {
            throw new ValidationException("Nominal penyesuaian harus lebih dari Rp 0.");
        }
        String cleanNote = note == null ? null : note.trim();
        if (cleanNote != null && cleanNote.length() > 200) {
            throw new ValidationException("Catatan penyesuaian maksimal 200 karakter.");
        }
        this.kind = kind;
        this.name = name.trim();
        this.amount = amount;
        this.taxable = kind == AdjustmentKind.EARNING && taxable;
        this.note = cleanNote;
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

    public int getPeriodYear() {
        return periodYear;
    }

    public int getPeriodMonth() {
        return periodMonth;
    }

    public AdjustmentKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public long getAmount() {
        return amount;
    }

    public boolean isTaxable() {
        return taxable;
    }

    public String getNote() {
        return note;
    }

    public int getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
