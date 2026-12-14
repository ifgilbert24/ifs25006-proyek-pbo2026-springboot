package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Data induk karyawan beserta kepesertaan BPJS, PTKP, dan rekening bank.
 */
public class Employee {

    private int id;
    private String employeeNo;
    private Integer userId;
    private String fullName;
    private int departmentId;
    private String positionTitle;
    private EmploymentType employmentType;
    private LocalDate joinDate;
    private LocalDate endDate;
    private EmployeeStatus status;
    private PtkpStatus ptkpStatus;
    private boolean hasNpwp;
    private String npwp;
    private String nik;
    private String bankName;
    private String bankAccountNo;
    private String bankAccountHolder;
    private boolean bpjsKesehatan;
    private boolean bpjsJht;
    private boolean bpjsJp;
    private int jkkRiskClass;
    private int version;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Employee(
            int id,
            String employeeNo,
            Integer userId,
            String fullName,
            int departmentId,
            String positionTitle,
            EmploymentType employmentType,
            LocalDate joinDate,
            LocalDate endDate,
            EmployeeStatus status,
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            String npwp,
            String nik,
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            boolean bpjsKesehatan,
            boolean bpjsJht,
            boolean bpjsJp,
            int jkkRiskClass,
            int version,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this.id = id;
        this.employeeNo = employeeNo;
        this.userId = userId;
        this.departmentId = departmentId;
        this.createdAt = createdAt;
        this.version = version;
        applyValidatedFields(
                fullName, departmentId, positionTitle, employmentType, joinDate, endDate,
                status, ptkpStatus, hasNpwp, npwp, nik, bankName, bankAccountNo, bankAccountHolder,
                bpjsKesehatan, bpjsJht, bpjsJp, jkkRiskClass, updatedAt
        );
    }

    public void update(
            String fullName,
            int departmentId,
            String positionTitle,
            EmploymentType employmentType,
            LocalDate joinDate,
            LocalDate endDate,
            EmployeeStatus status,
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            String npwp,
            String nik,
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            boolean bpjsKesehatan,
            boolean bpjsJht,
            boolean bpjsJp,
            int jkkRiskClass,
            LocalDateTime updatedAt
    ) {
        applyValidatedFields(
                fullName, departmentId, positionTitle, employmentType, joinDate, endDate,
                status, ptkpStatus, hasNpwp, npwp, nik, bankName, bankAccountNo, bankAccountHolder,
                bpjsKesehatan, bpjsJht, bpjsJp, jkkRiskClass, updatedAt
        );
    }

    public void deactivate(LocalDate endDate, LocalDateTime updatedAt) {
        if (endDate == null || endDate.isBefore(this.joinDate)) {
            throw new ValidationException("Tanggal berhenti wajib diisi dan tidak boleh sebelum tanggal masuk.");
        }
        this.status = EmployeeStatus.INACTIVE;
        this.endDate = endDate;
        this.updatedAt = updatedAt;
    }

    public void linkUser(Integer userId, LocalDateTime updatedAt) {
        this.userId = userId;
        this.updatedAt = updatedAt;
    }

    public void incrementVersion() {
        this.version++;
    }

    private void applyValidatedFields(
            String fullName,
            int departmentId,
            String positionTitle,
            EmploymentType employmentType,
            LocalDate joinDate,
            LocalDate endDate,
            EmployeeStatus status,
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            String npwp,
            String nik,
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            boolean bpjsKesehatan,
            boolean bpjsJht,
            boolean bpjsJp,
            int jkkRiskClass,
            LocalDateTime updatedAt
    ) {
        String cleanName = requireTrimmed(fullName, 1, 150, "Nama karyawan wajib 1 sampai 150 karakter.");
        String cleanPosition = requireTrimmed(positionTitle, 1, 100, "Jabatan wajib 1 sampai 100 karakter.");
        if (joinDate == null) {
            throw new ValidationException("Tanggal masuk wajib diisi.");
        }
        if (endDate != null && endDate.isBefore(joinDate)) {
            throw new ValidationException("Tanggal berakhir tidak boleh sebelum tanggal masuk.");
        }
        if (employmentType == EmploymentType.KONTRAK && endDate == null) {
            throw new ValidationException("Karyawan kontrak wajib memiliki tanggal akhir kontrak.");
        }
        if (status == EmployeeStatus.INACTIVE && endDate == null) {
            throw new ValidationException("Menonaktifkan karyawan wajib mengisi hari kerja terakhir.");
        }
        String cleanNik = requireDigits(nik, 16, 16, "NIK wajib tepat 16 digit angka.");
        String cleanNpwp = null;
        if (hasNpwp) {
            cleanNpwp = requireDigits(npwp, 15, 16, "NPWP wajib 15 sampai 16 digit angka.");
        }
        String cleanBank = requireTrimmed(bankName, 1, 50, "Nama bank wajib diisi maksimal 50 karakter.");
        String cleanAcc = requireDigits(bankAccountNo, 8, 20, "Nomor rekening bank wajib 8 sampai 20 digit angka.");
        String cleanHolder = requireTrimmed(bankAccountHolder, 1, 150, "Nama pemilik rekening wajib 1 sampai 150 karakter.");
        if (jkkRiskClass < 1 || jkkRiskClass > 5) {
            throw new ValidationException("Kelas risiko JKK harus bernilai 1 sampai 5.");
        }
        this.fullName = cleanName;
        this.departmentId = departmentId;
        this.positionTitle = cleanPosition;
        this.employmentType = employmentType;
        this.joinDate = joinDate;
        this.endDate = endDate;
        this.status = status;
        this.ptkpStatus = ptkpStatus;
        this.hasNpwp = hasNpwp;
        this.npwp = cleanNpwp;
        this.nik = cleanNik;
        this.bankName = cleanBank;
        this.bankAccountNo = cleanAcc;
        this.bankAccountHolder = cleanHolder;
        this.bpjsKesehatan = bpjsKesehatan;
        this.bpjsJht = bpjsJht;
        this.bpjsJp = bpjsJp;
        this.jkkRiskClass = jkkRiskClass;
        this.updatedAt = updatedAt;
    }

    private static String requireTrimmed(String raw, int min, int max, String message) {
        if (raw == null) {
            throw new ValidationException(message);
        }
        String trimmed = raw.trim();
        if (trimmed.length() < min || trimmed.length() > max) {
            throw new ValidationException(message);
        }
        return trimmed;
    }

    private static String requireDigits(String raw, int min, int max, String message) {
        if (raw == null) {
            throw new ValidationException(message);
        }
        String digits = raw.trim();
        if (digits.length() < min || digits.length() > max || !digits.chars().allMatch(Character::isDigit)) {
            throw new ValidationException(message);
        }
        return digits;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getEmployeeNo() {
        return employeeNo;
    }

    public void setEmployeeNo(String employeeNo) {
        this.employeeNo = employeeNo;
    }

    public Integer getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public int getDepartmentId() {
        return departmentId;
    }

    public String getPositionTitle() {
        return positionTitle;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public LocalDate getJoinDate() {
        return joinDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public EmployeeStatus getStatus() {
        return status;
    }

    public PtkpStatus getPtkpStatus() {
        return ptkpStatus;
    }

    public boolean isHasNpwp() {
        return hasNpwp;
    }

    public String getNpwp() {
        return npwp;
    }

    public String getNik() {
        return nik;
    }

    public String getBankName() {
        return bankName;
    }

    public String getBankAccountNo() {
        return bankAccountNo;
    }

    public String getBankAccountHolder() {
        return bankAccountHolder;
    }

    public boolean isBpjsKesehatan() {
        return bpjsKesehatan;
    }

    public boolean isBpjsJht() {
        return bpjsJht;
    }

    public boolean isBpjsJp() {
        return bpjsJp;
    }

    public int getJkkRiskClass() {
        return jkkRiskClass;
    }

    public int getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
