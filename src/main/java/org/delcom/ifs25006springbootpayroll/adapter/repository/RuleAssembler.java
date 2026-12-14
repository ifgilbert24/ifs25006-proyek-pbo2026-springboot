package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TaxBracket;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menyusun potret PayrollRules dari daftar parameter berversi dan tabel TER pada tanggal tertentu.
 */
public final class RuleAssembler {

    private RuleAssembler() {
    }

    public static PayrollRules assemble(
            LocalDate asOf,
            List<RuleEntry> allEntries,
            Map<String, List<TerRate>> terByCategory
    ) {
        Map<String, RuleEntry> active = new HashMap<>();
        allEntries.stream()
                .filter(e -> !e.effectiveFrom().isAfter(asOf))
                .sorted(Comparator.comparing(RuleEntry::effectiveFrom))
                .forEach(e -> active.put(e.code(), e));

        Map<PtkpStatus, Long> ptkp = new EnumMap<>(PtkpStatus.class);
        for (PtkpStatus status : PtkpStatus.values()) {
            ptkp.put(status, Long.parseLong(requireValue(active, "PTKP_" + status.name())));
        }

        List<TaxBracket> brackets = List.of(
                new TaxBracket(60_000_000L, dec(active, "PROG_RATE_1")),
                new TaxBracket(250_000_000L, dec(active, "PROG_RATE_2")),
                new TaxBracket(500_000_000L, dec(active, "PROG_RATE_3")),
                new TaxBracket(5_000_000_000L, dec(active, "PROG_RATE_4")),
                new TaxBracket(null, dec(active, "PROG_RATE_5"))
        );

        Map<Integer, BigDecimal> jkk = Map.of(
                1, dec(active, "BPJS_JKK_1"),
                2, dec(active, "BPJS_JKK_2"),
                3, dec(active, "BPJS_JKK_3"),
                4, dec(active, "BPJS_JKK_4"),
                5, dec(active, "BPJS_JKK_5")
        );

        return new PayrollRules(
                asOf,
                Map.copyOf(ptkp),
                brackets,
                dec(active, "JOB_EXPENSE_RATE"),
                Long.parseLong(requireValue(active, "JOB_EXPENSE_CAP")),
                dec(active, "PPH21_NO_NPWP_SURCHARGE"),
                dec(active, "BPJS_KES_EMP"),
                dec(active, "BPJS_KES_ER"),
                Long.parseLong(requireValue(active, "BPJS_KES_CAP")),
                dec(active, "BPJS_JHT_EMP"),
                dec(active, "BPJS_JHT_ER"),
                dec(active, "BPJS_JP_EMP"),
                dec(active, "BPJS_JP_ER"),
                Long.parseLong(requireValue(active, "BPJS_JP_CAP")),
                jkk,
                dec(active, "BPJS_JKM_ER"),
                Integer.parseInt(requireValue(active, "OT_DIVISOR")),
                dec(active, "OT_WD_1"),
                dec(active, "OT_WD_NEXT"),
                dec(active, "OT_RD_1_8"),
                dec(active, "OT_RD_9"),
                dec(active, "OT_RD_10_11"),
                dec(active, "OT_WD_WARN_LIMIT"),
                RoundingMode.valueOf(requireValue(active, "ROUNDING_MODE")),
                terByCategory,
                Long.parseLong(requireValue(active, "MINIMUM_WAGE")),
                Boolean.parseBoolean(requireValue(active, "PPH21_ALLOW_NEGATIVE"))
        );
    }

    private static BigDecimal dec(Map<String, RuleEntry> active, String code) {
        return new BigDecimal(requireValue(active, code));
    }

    private static String requireValue(Map<String, RuleEntry> active, String code) {
        RuleEntry entry = active.get(code);
        if (entry == null) {
            throw new IllegalStateException("Aturan payroll tidak ditemukan: " + code);
        }
        return entry.value();
    }
}
