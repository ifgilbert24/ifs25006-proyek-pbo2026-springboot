package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;

/**
 * Mengisi data awal aturan regulasi dan tabel TER hanya bila tabel masih kosong.
 */
public final class RuleSeed {

    private static final String NOTE_PMK_101 = "PMK 101/PMK.010/2016";

    private RuleSeed() {
    }

    public static List<RuleEntry> defaultEntries() {
        LocalDate ptkpDate = LocalDate.of(2016, 1, 1);
        LocalDate hppDate = LocalDate.of(2022, 1, 1);
        LocalDate bpjsTkDate = LocalDate.of(2015, 7, 1);
        LocalDate bpjsKesDate = LocalDate.of(2020, 5, 1);
        LocalDate otDate = LocalDate.of(2021, 2, 2);
        LocalDate pmk168Date = LocalDate.of(2024, 1, 1);

        return List.of(
                new RuleEntry("PTKP_TK0", "54000000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_TK1", "58500000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_TK2", "63000000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_TK3", "67500000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_K0", "58500000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_K1", "63000000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_K2", "67500000", ptkpDate, NOTE_PMK_101),
                new RuleEntry("PTKP_K3", "72000000", ptkpDate, NOTE_PMK_101),

                new RuleEntry("PROG_RATE_1", "0.05", hppDate, "UU HPP Pasal 17 (s.d. 60 jt)"),
                new RuleEntry("PROG_RATE_2", "0.15", hppDate, "UU HPP Pasal 17 (>60 jt s.d. 250 jt)"),
                new RuleEntry("PROG_RATE_3", "0.25", hppDate, "UU HPP Pasal 17 (>250 jt s.d. 500 jt)"),
                new RuleEntry("PROG_RATE_4", "0.30", hppDate, "UU HPP Pasal 17 (>500 jt s.d. 5 M)"),
                new RuleEntry("PROG_RATE_5", "0.35", hppDate, "UU HPP Pasal 17 (>5 M)"),

                new RuleEntry("JOB_EXPENSE_RATE", "0.05", pmk168Date, "PMK 168/2023 Biaya Jabatan 5%"),
                new RuleEntry("JOB_EXPENSE_CAP", "500000", pmk168Date, "PMK 168/2023 Maksimal Rp500.000/bln"),
                new RuleEntry("PPH21_NO_NPWP_SURCHARGE", "0.20", ptkpDate, "UU PPh Pasal 21 ayat (5a)"),
                new RuleEntry("PPH21_ALLOW_NEGATIVE", "true", pmk168Date, "PMK 168/2023 Pengembalian lebih potong"),
                new RuleEntry("ROUNDING_MODE", "HALF_UP", pmk168Date, "Pembulatan standar setengah naik"),

                new RuleEntry("BPJS_KES_EMP", "0.01", bpjsKesDate, "Perpres 64/2020 Karyawan 1%"),
                new RuleEntry("BPJS_KES_ER", "0.04", bpjsKesDate, "Perpres 64/2020 Perusahaan 4%"),
                new RuleEntry("BPJS_KES_CAP", "12000000", bpjsKesDate, "Perpres 64/2020 Batas atas Rp12.000.000"),

                new RuleEntry("BPJS_JHT_EMP", "0.02", bpjsTkDate, "PP 46/2015 JHT Karyawan 2%"),
                new RuleEntry("BPJS_JHT_ER", "0.037", bpjsTkDate, "PP 46/2015 JHT Perusahaan 3,7%"),
                new RuleEntry("BPJS_JP_EMP", "0.01", bpjsTkDate, "PP 45/2015 JP Karyawan 1%"),
                new RuleEntry("BPJS_JP_ER", "0.02", bpjsTkDate, "PP 45/2015 JP Perusahaan 2%"),
                new RuleEntry("BPJS_JP_CAP", "10547400", LocalDate.of(2025, 3, 1), "BPJS TK Batas JP Mar 2025"),
                new RuleEntry("BPJS_JP_CAP", "11086300", LocalDate.of(2026, 3, 1), "BPJS TK Batas JP Mar 2026"),
                new RuleEntry("BPJS_JKK_1", "0.0024", bpjsTkDate, "PP 44/2015 JKK Kelas 1"),
                new RuleEntry("BPJS_JKK_2", "0.0054", bpjsTkDate, "PP 44/2015 JKK Kelas 2"),
                new RuleEntry("BPJS_JKK_3", "0.0089", bpjsTkDate, "PP 44/2015 JKK Kelas 3"),
                new RuleEntry("BPJS_JKK_4", "0.0127", bpjsTkDate, "PP 44/2015 JKK Kelas 4"),
                new RuleEntry("BPJS_JKK_5", "0.0174", bpjsTkDate, "PP 44/2015 JKK Kelas 5"),
                new RuleEntry("BPJS_JKM_ER", "0.0030", bpjsTkDate, "PP 44/2015 JKM Perusahaan 0,30%"),

                new RuleEntry("OT_DIVISOR", "173", otDate, "PP 35/2021 Pembagi upah sejam"),
                new RuleEntry("OT_WD_1", "1.5", otDate, "PP 35/2021 Hari kerja jam ke-1"),
                new RuleEntry("OT_WD_NEXT", "2.0", otDate, "PP 35/2021 Hari kerja jam berikutnya"),
                new RuleEntry("OT_RD_1_8", "2.0", otDate, "PP 35/2021 Hari istirahat jam 1-8"),
                new RuleEntry("OT_RD_9", "3.0", otDate, "PP 35/2021 Hari istirahat jam ke-9"),
                new RuleEntry("OT_RD_10_11", "4.0", otDate, "PP 35/2021 Hari istirahat jam 10-11"),
                new RuleEntry("OT_WD_WARN_LIMIT", "72.0", otDate, "PP 35/2021 Batas 4 jam/hari (18 jam/minggu)"),
                new RuleEntry("MINIMUM_WAGE", "5396761", LocalDate.of(2025, 1, 1), "Acuan UMP DKI Jakarta")
        );
    }

    public static void seedIfEmpty(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (countPayrollRules(conn) == 0) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO payroll_rules (code, value, effective_from, source_note) VALUES (?, ?, ?, ?)"
                    )) {
                        for (RuleEntry entry : defaultEntries()) {
                            ps.setString(1, entry.code());
                            ps.setString(2, entry.value());
                            ps.setDate(3, Date.valueOf(entry.effectiveFrom()));
                            ps.setString(4, entry.sourceNote());
                            ps.addBatch();
                        }
                        ps.executeBatch();
                    }
                }
                if (countTerRates(conn) == 0) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO tax_ter_rates (category, lower_bound, upper_bound, rate, effective_from) VALUES (?, ?, ?, ?, ?)"
                    )) {
                        for (TerRate rate : TerSeedData.allRates()) {
                            ps.setString(1, rate.category());
                            ps.setLong(2, rate.lowerBound());
                            if (rate.upperBound() == null) {
                                ps.setNull(3, Types.BIGINT);
                            } else {
                                ps.setLong(3, rate.upperBound());
                            }
                            ps.setBigDecimal(4, rate.rate());
                            ps.setDate(5, Date.valueOf(rate.effectiveFrom()));
                            ps.addBatch();
                        }
                        ps.executeBatch();
                    }
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal mengisi data awal aturan payroll.", ex);
        }
    }

    private static int countPayrollRules(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM payroll_rules")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static int countTerRates(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM tax_ter_rates")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
