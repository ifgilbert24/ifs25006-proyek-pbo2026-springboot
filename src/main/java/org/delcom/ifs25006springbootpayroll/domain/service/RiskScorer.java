package org.delcom.ifs25006springbootpayroll.domain.service;

import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskItem;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskReport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Penghitung skor risiko deterministik untuk memeriksa lonjakan gaji, lembur ekstrem, neto negatif, dan duplikasi rekening.
 */
public final class RiskScorer {

    private RiskScorer() {
    }

    public static RiskReport score(
            int runId,
            List<PayrollItem> currentItems,
            List<PayrollItem> previousItems,
            Map<Integer, String> bankAccountHashes
    ) {
        List<RiskItem> findings = new ArrayList<>();
        Map<String, PayrollItem> prevMap = new HashMap<>();
        if (previousItems != null) {
            for (PayrollItem prev : previousItems) {
                prevMap.put(prev.getEmployeeNo(), prev);
            }
        }

        List<Long> overtimes = new ArrayList<>();
        Map<String, List<String>> hashOwners = new HashMap<>();
        for (PayrollItem item : currentItems) {
            if (item.getNetPay() < 0L) {
                findings.add(new RiskItem(item.getEmployeeNo(), "NETO_NEGATIF", "TINGGI", 40,
                        "Gaji bersih negatif (" + item.getNetPay() + ")"));
            }
            PayrollItem prev = prevMap.get(item.getEmployeeNo());
            if (prev != null && prev.getGrossIncome() > 0L) {
                long jumpPct = Math.abs(item.getGrossIncome() - prev.getGrossIncome()) * 100L / prev.getGrossIncome();
                if (jumpPct > 30L) {
                    findings.add(new RiskItem(item.getEmployeeNo(), "LONJAKAN_BRUTO", "SEDANG", 20,
                            "Perubahan penghasilan bruto " + jumpPct + "% dibanding periode sebelumnya"));
                }
            }
            long ot = overtimeAmount(item);
            if (ot > 0L) {
                overtimes.add(ot);
            }
            if (bankAccountHashes != null) {
                String hash = bankAccountHashes.get(item.getEmployeeId());
                if (hash != null && !hash.isBlank()) {
                    hashOwners.computeIfAbsent(hash, k -> new ArrayList<>()).add(item.getEmployeeNo());
                }
            }
        }

        if (overtimes.size() >= 4) {
            Collections.sort(overtimes);
            long q1 = overtimes.get(overtimes.size() / 4);
            long q3 = overtimes.get((overtimes.size() * 3) / 4);
            double threshold = q3 + 1.5 * (q3 - q1);
            for (PayrollItem item : currentItems) {
                long ot = overtimeAmount(item);
                if (ot > threshold) {
                    findings.add(new RiskItem(item.getEmployeeNo(), "LEMBUR_EKSTREM", "SEDANG", 15,
                            "Nominal lembur (" + ot + ") melampaui batas Q3 + 1.5xIQR"));
                }
            }
        }

        for (Map.Entry<String, List<String>> entry : hashOwners.entrySet()) {
            if (entry.getValue().size() > 1) {
                findings.add(new RiskItem(String.join(", ", entry.getValue()), "DUPLIKASI_REKENING", "TINGGI", 35,
                        "Nomor rekening sama terdeteksi pada " + entry.getValue().size() + " karyawan"));
            }
        }

        if (previousItems != null && !previousItems.isEmpty()) {
            long headDiffPct = Math.abs(currentItems.size() - previousItems.size()) * 100L / previousItems.size();
            if (headDiffPct >= 20L) {
                findings.add(new RiskItem("PERUSAHAAN", "PERUBAHAN_JUMLAH_KARYAWAN", "RENDAH", 10,
                        "Jumlah karyawan berubah " + headDiffPct + "% dibanding periode sebelumnya"));
            }
        }

        findings.sort(Comparator.comparingInt(RiskItem::score).reversed());
        int totalScore = Math.min(100, findings.stream().mapToInt(RiskItem::score).sum());
        String summary = findings.isEmpty()
                ? "Tidak ada anomali deterministik terdeteksi."
                : findings.size() + " indikator risiko ditemukan (skor " + totalScore + "/100).";
        return new RiskReport(runId, totalScore, List.copyOf(findings), summary);
    }

    private static long overtimeAmount(PayrollItem item) {
        long sum = 0L;
        for (PayrollLine line : item.getLines()) {
            if (line.code() == LineCode.OVERTIME) {
                sum += line.amount();
            }
        }
        return sum;
    }
}
