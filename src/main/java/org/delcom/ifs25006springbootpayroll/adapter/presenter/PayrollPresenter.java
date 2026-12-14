package org.delcom.ifs25006springbootpayroll.adapter.presenter;

import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Pemformat tampilan nilai uang Rupiah, persen, tanggal, status, dan penyamaran data sensitif.
 */
public class PayrollPresenter {

    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");
    private static final DecimalFormatSymbols ID_SYMBOLS = DecimalFormatSymbols.getInstance(ID_LOCALE);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", ID_LOCALE);
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", ID_LOCALE);
    private static final String[] MONTH_NAMES = {
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    };

    public String rupiah(long amount) {
        DecimalFormat fmt = new DecimalFormat("#,##0", ID_SYMBOLS);
        if (amount < 0L) {
            long abs = Math.abs(amount);
            return "\u2212Rp " + fmt.format(abs);
        }
        return "Rp " + fmt.format(amount);
    }

    public String compactRupiah(long amount) {
        long abs = Math.abs(amount);
        if (abs < 1_000_000L) {
            return rupiah(amount);
        }
        String prefix = amount < 0L ? "\u2212Rp " : "Rp ";
        DecimalFormat fmt = new DecimalFormat("0.#", ID_SYMBOLS);
        if (abs >= 1_000_000_000L) {
            double val = abs / 1_000_000_000.0;
            return prefix + fmt.format(val) + " M";
        }
        double val = abs / 1_000_000.0;
        return prefix + fmt.format(val) + " jt";
    }

    public String percent(BigDecimal rate) {
        BigDecimal pct = rate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
        DecimalFormat fmt = new DecimalFormat("0.00", ID_SYMBOLS);
        return fmt.format(pct) + "%";
    }

    public String periodLabel(int year, int month) {
        return MONTH_NAMES[month - 1] + " " + year;
    }

    public String date(LocalDate date) {
        return date == null ? "-" : DATE_FMT.format(date);
    }

    public String dateTime(LocalDateTime dateTime) {
        return dateTime == null ? "-" : DATETIME_FMT.format(dateTime);
    }

    public String statusLabel(RunStatus status) {
        return switch (status) {
            case DRAFT -> "Draf";
            case CALCULATED -> "Terhitung";
            case APPROVED -> "Disetujui";
            case PAID -> "Dibayar";
        };
    }

    public String employeeStatusLabel(EmployeeStatus status) {
        return switch (status) {
            case ACTIVE -> "Aktif";
            case INACTIVE -> "Nonaktif";
        };
    }

    public String employmentTypeLabel(EmploymentType type) {
        return switch (type) {
            case TETAP -> "Tetap";
            case KONTRAK -> "Kontrak";
        };
    }

    public String taxMethodLabel(TaxMethod method) {
        return switch (method) {
            case TER -> "TER Bulanan";
            case ANNUAL -> "Tahunan (Pasal 17)";
            case NONE -> "Nihil";
        };
    }

    public String ptkpLabel(PtkpStatus status) {
        return status.label();
    }

    public String roleLabel(Role role) {
        return switch (role) {
            case ADMIN -> "Admin";
            case HR -> "HR";
            case FINANCE -> "Finance";
            case EMPLOYEE -> "Karyawan";
        };
    }

    public String lineCodeLabel(LineCode code) {
        return switch (code) {
            case BASIC -> "Gaji Pokok";
            case ALLOWANCE_FIXED -> "Tunjangan Tetap";
            case ALLOWANCE_DAILY -> "Tunjangan Harian";
            case OVERTIME -> "Lembur";
            case ADJ_EARNING -> "Penambahan Lainnya";
            case ABSENCE -> "Potongan Alpha";
            case BPJS_KES_EMP -> "BPJS Kesehatan (Karyawan)";
            case BPJS_JHT_EMP -> "BPJS JHT (Karyawan)";
            case BPJS_JP_EMP -> "BPJS JP (Karyawan)";
            case ADJ_DEDUCTION -> "Potongan Lainnya";
            case BPJS_KES_ER -> "BPJS Kesehatan (Perusahaan)";
            case BPJS_JHT_ER -> "BPJS JHT (Perusahaan)";
            case BPJS_JP_ER -> "BPJS JP (Perusahaan)";
            case BPJS_JKK_ER -> "BPJS JKK (Perusahaan)";
            case BPJS_JKM_ER -> "BPJS JKM (Perusahaan)";
            case PPH21 -> "PPh 21";
        };
    }

    public String auditActionLabel(AuditAction action) {
        return switch (action) {
            case LOGIN_FAILED -> "Login Gagal";
            case LOGIN_LOCKED -> "Akun Terkunci";
            case PASSWORD_CHANGED -> "Ubah Kata Sandi";
            case USER_CREATED -> "Buat Pengguna";
            case USER_UPDATED -> "Ubah Pengguna";
            case USER_DEACTIVATED -> "Nonaktifkan Pengguna";
            case USER_PASSWORD_RESET -> "Reset Kata Sandi";
            case DEPARTMENT_CREATED -> "Buat Departemen";
            case DEPARTMENT_UPDATED -> "Ubah Departemen";
            case DEPARTMENT_DELETED -> "Hapus Departemen";
            case EMPLOYEE_CREATED -> "Buat Karyawan";
            case EMPLOYEE_UPDATED -> "Ubah Karyawan";
            case EMPLOYEE_DEACTIVATED -> "Nonaktifkan Karyawan";
            case SALARY_CHANGED -> "Ubah Gaji Pokok";
            case ALLOWANCES_UPDATED -> "Ubah Tunjangan";
            case OPENING_BALANCE_SAVED -> "Simpan Saldo Awal";
            case SENSITIVE_REVEALED -> "Lihat Data Sensitif";
            case ATTENDANCE_SAVED -> "Simpan Absensi";
            case ATTENDANCE_FILL_FULL -> "Isi Hadir Penuh";
            case ATTENDANCE_IMPORTED -> "Impor Absensi CSV";
            case ADJUSTMENT_CREATED -> "Tambah Penyesuaian";
            case ADJUSTMENT_UPDATED -> "Ubah Penyesuaian";
            case ADJUSTMENT_DELETED -> "Hapus Penyesuaian";
            case RUN_CREATED -> "Buat Run Payroll";
            case RUN_CALCULATED -> "Hitung Payroll";
            case RUN_MARKED_STALE -> "Run Ditandai Usang";
            case RUN_APPROVED -> "Setujui Payroll";
            case RUN_REJECTED -> "Tolak Payroll";
            case RUN_PAID -> "Tandai Dibayar";
            case RUN_DELETED -> "Hapus Run Payroll";
            case BANK_EXPORTED -> "Ekspor Transfer Bank";
            case RULES_UPDATED -> "Perbarui Aturan";
            case AI_ASSIST_USED -> "Asisten AI";
        };
    }

    public String maskNik(String nik) {
        return maskTail(nik, 4);
    }

    public String maskNpwp(String npwp) {
        return maskTail(npwp, 3);
    }

    public String maskAccount(String accountNo) {
        return maskTail(accountNo, 4);
    }

    private static String maskTail(String value, int keepDigits) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        String trimmed = value.trim();
        if (trimmed.length() <= keepDigits) {
            return trimmed;
        }
        int maskedLen = trimmed.length() - keepDigits;
        return "\u2022".repeat(maskedLen) + trimmed.substring(maskedLen);
    }
}
