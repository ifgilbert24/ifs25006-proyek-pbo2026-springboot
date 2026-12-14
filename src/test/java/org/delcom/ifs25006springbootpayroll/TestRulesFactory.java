package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.repository.TerSeedData;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.TaxBracket;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Pabrik aturan payroll terverifikasi tahun 2026 untuk unit test dan golden test.
 */
public final class TestRulesFactory {

    private TestRulesFactory() {
    }

    public static PayrollRules default2026(boolean allowNegativePph) {
        Map<String, List<TerRate>> terMap = TerSeedData.allRates().stream()
                .collect(Collectors.groupingBy(TerRate::category));
        return new PayrollRules(
                LocalDate.of(2026, 3, 1),
                Map.of(
                        PtkpStatus.TK0, 54_000_000L,
                        PtkpStatus.TK1, 58_500_000L,
                        PtkpStatus.TK2, 63_000_000L,
                        PtkpStatus.TK3, 67_500_000L,
                        PtkpStatus.K0, 58_500_000L,
                        PtkpStatus.K1, 63_000_000L,
                        PtkpStatus.K2, 67_500_000L,
                        PtkpStatus.K3, 72_000_000L
                ),
                List.of(
                        new TaxBracket(60_000_000L, new BigDecimal("0.05")),
                        new TaxBracket(250_000_000L, new BigDecimal("0.15")),
                        new TaxBracket(500_000_000L, new BigDecimal("0.25")),
                        new TaxBracket(5_000_000_000L, new BigDecimal("0.30")),
                        new TaxBracket(null, new BigDecimal("0.35"))
                ),
                new BigDecimal("0.05"),
                500_000L,
                new BigDecimal("0.20"),
                new BigDecimal("0.01"),
                new BigDecimal("0.04"),
                12_000_000L,
                new BigDecimal("0.02"),
                new BigDecimal("0.037"),
                new BigDecimal("0.01"),
                new BigDecimal("0.02"),
                11_086_300L,
                Map.of(
                        1, new BigDecimal("0.0024"),
                        2, new BigDecimal("0.0054"),
                        3, new BigDecimal("0.0089"),
                        4, new BigDecimal("0.0127"),
                        5, new BigDecimal("0.0174")
                ),
                new BigDecimal("0.0030"),
                173,
                new BigDecimal("1.5"),
                new BigDecimal("2.0"),
                new BigDecimal("2.0"),
                new BigDecimal("3.0"),
                new BigDecimal("4.0"),
                new BigDecimal("72.0"),
                RoundingMode.HALF_UP,
                terMap,
                5_396_761L,
                allowNegativePph
        );
    }
}
