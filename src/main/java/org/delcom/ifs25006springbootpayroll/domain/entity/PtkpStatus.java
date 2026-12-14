package org.delcom.ifs25006springbootpayroll.domain.entity;

/**
 * Status Penghasilan Tidak Kena Pajak dan pemetaan kategori TER PP 58/2023.
 */
public enum PtkpStatus {
    TK0("A", "TK/0"),
    TK1("A", "TK/1"),
    TK2("B", "TK/2"),
    TK3("B", "TK/3"),
    K0("A", "K/0"),
    K1("B", "K/1"),
    K2("B", "K/2"),
    K3("C", "K/3");

    private final String terCategory;
    private final String label;

    PtkpStatus(String terCategory, String label) {
        this.terCategory = terCategory;
        this.label = label;
    }

    public String terCategory() {
        return terCategory;
    }

    public String label() {
        return label;
    }
}
