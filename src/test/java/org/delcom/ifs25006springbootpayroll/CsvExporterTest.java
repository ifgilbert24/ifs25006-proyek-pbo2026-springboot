package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.export.CsvExporter;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.model.BankTransferRow;
import org.delcom.ifs25006springbootpayroll.domain.model.BpjsRecapRow;
import org.delcom.ifs25006springbootpayroll.domain.model.PphRecapRow;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvExporterTest {

    @Test
    void exportsBomInjectionSafeRfc4180CsvFiles() {
        PayrollPresenter presenter = new PayrollPresenter();
        CsvExporter exporter = new CsvExporter(null, presenter);
        CsvExporter commaExporter = new CsvExporter(",", presenter);
        CsvExporter blankExporter = new CsvExporter(" ", presenter);

        byte[] bankBytes = exporter.exportBankTransfer(List.of(
                new BankTransferRow("EMP-0001", "=cmd|'/C calc'!A0", "BCA;Cabang", "12345678", 9_500_000L, "Gaji \"Des\" 2026\nBaris2"),
                new BankTransferRow("EMP-0002", "+Budi", "BNI", "87654321", 5_000_000L, null),
                new BankTransferRow("EMP-0003", "-Sari", "BRI", "@123", 4_000_000L, "\tRef\r"),
                new BankTransferRow("EMP-0004", "\rDewi", "Mandiri", "", 3_000_000L, "Baris1\nBaris2")
        ));
        String bankCsv = new String(bankBytes, StandardCharsets.UTF_8);
        assertTrue(bankCsv.startsWith("\uFEFFNo Karyawan;"));
        assertTrue(bankCsv.contains("'=cmd|'/C calc'!A0;\"BCA;Cabang\";12345678;9500000;\"Gaji \"\"Des\"\" 2026\nBaris2\""));
        assertTrue(bankCsv.contains("'+Budi"));
        assertTrue(bankCsv.contains("'-Sari"));
        assertTrue(bankCsv.contains("'@123"));
        assertTrue(bankCsv.contains("'\tRef"));
        assertTrue(bankCsv.contains("'\rDewi"));

        String bpjsCsv = new String(commaExporter.exportBpjsRecap(List.of(
                new BpjsRecapRow("EMP-0001", "Budi", 10, 40, 20, 37, 10, 20, 2, 3)
        )), StandardCharsets.UTF_8);
        assertTrue(bpjsCsv.contains("EMP-0001,Budi,10,40,20,37,10,20,2,3"));

        String pphCsv = new String(blankExporter.exportPphRecap(List.of(
                new PphRecapRow("EMP-0001", "Budi", "TK/0", true, TaxMethod.TER, 10_000_000L, 250_000L),
                new PphRecapRow("EMP-0002", "Sari", "K/1", false, TaxMethod.ANNUAL, 8_000_000L, -50_000L)
        )), StandardCharsets.UTF_8);
        assertTrue(pphCsv.contains("Ya;TER Bulanan;10000000;250000"));
        assertTrue(pphCsv.contains("Tidak;Tahunan (Pasal 17);8000000;-50000"));
    }
}
