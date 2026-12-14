package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

/**
 * Departemen tempat karyawan bernaung.
 */
public class Department {

    private int id;
    private String name;

    public Department(int id, String name) {
        this.id = id;
        this.name = normalizeName(name);
    }

    public static String normalizeName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new ValidationException("Nama departemen tidak boleh kosong.");
        }
        String cleaned = raw.trim();
        if (cleaned.length() > 100) {
            throw new ValidationException("Nama departemen maksimal 100 karakter.");
        }
        return cleaned;
    }

    public void rename(String name) {
        this.name = normalizeName(name);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }
}
