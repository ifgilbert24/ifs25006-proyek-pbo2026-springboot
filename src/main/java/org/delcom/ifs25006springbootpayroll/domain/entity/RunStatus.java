package org.delcom.ifs25006springbootpayroll.domain.entity;

/**
 * Siklus status run penggajian bulanan.
 */
public enum RunStatus {
    DRAFT,
    CALCULATED,
    APPROVED,
    PAID;

    public boolean isLocked() {
        return this == APPROVED || this == PAID;
    }
}
