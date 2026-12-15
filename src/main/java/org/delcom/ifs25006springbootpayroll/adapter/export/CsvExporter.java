package org.delcom.ifs25006springbootpayroll.adapter.export;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.model.BankTransferRow;
import org.delcom.ifs25006springbootpayroll.domain.model.BpjsRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.model.PphRecapRow;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Penulis berkas CSV UTF-8 dengan BOM, aturan kutip RFC 4180, dan proteksi CSV injection.
 */
public class CsvExporter {

    private static final String UTF8_BOM = "\uFEFF";
    private static final String COL_EMPLOYEE_NO = "No Karyawan";
    private final String delimiter;
    private final PayrollPresenter presenter;

    public CsvExporter(String delimiter, PayrollPresenter presenter) {
        this.delimiter = (delimiter == null || delimiter.isBlank()) ? ";" : delimiter;
        this.presenter = presenter;
    }

    public byte[] exportBankTransfer(List<BankTransferRow> rows) {
        StringBuilder sb = new StringBuilder(UTF8_BOM);
        appendRow(sb, List.of(
                textCell(COL_EMPLOYEE_NO),
                textCell("Nama Pemilik Rekening"),
                textCell("Bank"),
                textCell("Nomor Rekening"),
                textCell("Jumlah Neto"),
                textCell("Berita")
        ));
        for (BankTransferRow row : rows) {
            appendRow(sb, List.of(
                    textCell(row.employeeNo()),
                    textCell(row.accountHolder()),
                    textCell(row.bankName()),
                    textCell(row.accountNo()),
                    String.valueOf(row.netPay()),
                    textCell(row.reference())
            ));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportBpjsRecap(List<BpjsRecapRow> rows) {
        StringBuilder sb = new StringBuilder(UTF8_BOM);
        appendRow(sb, List.of(
                textCell(COL_EMPLOYEE_NO),
                textCell("Nama Karyawan"),
                textCell("Kes Karyawan"),
                textCell("Kes Perusahaan"),
                textCell("JHT Karyawan"),
                textCell("JHT Perusahaan"),
                textCell("JP Karyawan"),
                textCell("JP Perusahaan"),
                textCell("JKK Perusahaan"),
                textCell("JKM Perusahaan")
        ));
        for (BpjsRecapRow row : rows) {
            appendRow(sb, List.of(
                    textCell(row.employeeNo()),
                    textCell(row.employeeName()),
                    String.valueOf(row.kesEmp()),
                    String.valueOf(row.kesEr()),
                    String.valueOf(row.jhtEmp()),
                    String.valueOf(row.jhtEr()),
                    String.valueOf(row.jpEmp()),
                    String.valueOf(row.jpEr()),
                    String.valueOf(row.jkkEr()),
                    String.valueOf(row.jkmEr())
            ));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportPphRecap(List<PphRecapRow> rows) {
        StringBuilder sb = new StringBuilder(UTF8_BOM);
        appendRow(sb, List.of(
                textCell(COL_EMPLOYEE_NO),
                textCell("Nama Karyawan"),
                textCell("PTKP"),
                textCell("NPWP"),
                textCell("Metode"),
                textCell("Penghasilan Bruto"),
                textCell("PPh 21")
        ));
        for (PphRecapRow row : rows) {
            appendRow(sb, List.of(
                    textCell(row.employeeNo()),
                    textCell(row.employeeName()),
                    textCell(row.ptkpLabel()),
                    textCell(row.hasNpwp() ? "Ya" : "Tidak"),
                    textCell(presenter.taxMethodLabel(row.taxMethod())),
                    String.valueOf(row.grossIncome()),
                    String.valueOf(row.pph21())
            ));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void appendRow(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(delimiter);
            }
            sb.append(cells.get(i));
        }
        sb.append("\r\n");
    }

    private String textCell(String raw) {
        if (raw == null) {
            return "";
        }
        String safe = raw;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        boolean mustQuote = safe.contains(delimiter)
                || safe.contains("\"")
                || safe.contains("\n")
                || safe.contains("\r");
        if (!mustQuote) {
            return safe;
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
