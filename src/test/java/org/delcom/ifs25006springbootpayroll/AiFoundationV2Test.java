package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.ai.AiMetricsTracker;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiRateLimiter;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiResponseCache;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAiFeedbackRepository;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;
import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.RiskReport;
import org.delcom.ifs25006springbootpayroll.domain.model.ScenarioResult;
import org.delcom.ifs25006springbootpayroll.domain.service.AiNumberVerifier;
import org.delcom.ifs25006springbootpayroll.domain.service.AiPromptSanitizer;
import org.delcom.ifs25006springbootpayroll.domain.service.RiskScorer;
import org.delcom.ifs25006springbootpayroll.domain.service.ScenarioSimulator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiFoundationV2Test {

    private static final class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zone = ZoneId.of("Asia/Jakarta");

        private MutableClock(String iso) {
            this.instant = Instant.parse(iso);
        }

        void advanceSeconds(long sec) {
            instant = instant.plusSeconds(sec);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @Test
    void sanitizerMasksEmailPhoneAndEmployeeNames() {
        String raw = "Hubungi Budi Santoso (budi@pt.co.id / +6281234567890) atau 081298765432 dan Adi.";
        Map<String, String> names = Map.of("Budi Santoso", "EMP-0005", "Kosong", "   ", "AB", "EMP-0001");
        String masked = AiPromptSanitizer.sanitize(raw, names);
        assertFalse(masked.contains("Budi Santoso"));
        assertFalse(masked.contains("budi@pt.co.id"));
        assertFalse(masked.contains("081298765432"));
        assertTrue(masked.contains("EMP-0005"));
        assertTrue(masked.contains("[EMAIL-DISAMARKAN]"));
        assertTrue(masked.contains("[TELP-DISAMARKAN]"));

        assertTrue(AiPromptSanitizer.sanitize("Teks untuk Kosong.", names).contains("[NAMA-DISAMARKAN]"));
        assertEquals("", AiPromptSanitizer.sanitize("", names));
        assertEquals("Halo", AiPromptSanitizer.sanitize("Halo", Map.of()));
        assertEquals("Halo", AiPromptSanitizer.sanitize("Halo", null));
    }

    @Test
    void numberVerifierFlagsInventedFiguresAndAcceptsContextAndYears() {
        assertTrue(AiNumberVerifier.verify(null, "10.000").verified());
        assertTrue(AiNumberVerifier.verify("   ", "10.000").verified());

        String context = "Tahun 2026 Total Bruto Rp 15.000.000 dan Neto Rp 12.500.000.";
        AiNumberVerifier.VerificationResult ok = AiNumberVerifier.verify(
                "Pada 2026 bruto mencapai 15000000 serta neto Rp 12.500.000.", context);
        assertTrue(ok.verified());

        AiNumberVerifier.VerificationResult bad = AiNumberVerifier.verify(
                "Total bonus 99.000.000 dan 99.000.000 dengan tahun 1850 serta 2500.", "");
        assertFalse(bad.verified());
        assertEquals(3, bad.unverifiedNumbers().size());
        assertTrue(AiNumberVerifier.verify("Gaji tahun 2025 aman.", null).verified());
    }

    @Test
    void riskScorerDetectsNegativeNetGrossJumpExtremeOvertimeDuplicateBankAndHeadcount() {
        PayrollItem neg = item(1, "EMP-0001", 5_000_000L, -100_000L, 1_000_000L);
        PayrollItem jump = item(2, "EMP-0002", 14_000_000L, 12_000_000L, 1_200_000L);
        PayrollItem otLow1 = item(3, "EMP-0003", 6_000_000L, 5_500_000L, 1_000_000L);
        PayrollItem otLow2 = item(4, "EMP-0004", 6_000_000L, 5_500_000L, 1_100_000L);
        PayrollItem otExtreme = item(5, "EMP-0005", 10_000_000L, 9_000_000L, 9_500_000L);
        PayrollItem noOt = new PayrollItem(
                6, 1, 6, "EMP-0006", "K6", "Ops", "Staff", PtkpStatus.TK0, true,
                "BCA", "111", "K6", 5_000_000L, 5_000_000L, 0L, 0L, 5_000_000L, 5_200_000L, TaxMethod.TER,
                List.of(new PayrollLine(0, 0, LineKind.EARNING, LineCode.BASIC, "Gaji", 5_000_000L, true))
        );

        PayrollItem prev2 = item(2, "EMP-0002", 8_000_000L, 7_500_000L, 500_000L);
        PayrollItem prevZeroGross = item(1, "EMP-0001", 0L, 0L, 0L);

        Map<Integer, String> hashes = Map.of(1, "HASH_DUP", 2, "HASH_DUP", 3, "   ", 4, "HASH_UNIQ");
        RiskReport report = RiskScorer.score(
                10,
                List.of(neg, jump, otLow1, otLow2, otExtreme, noOt),
                List.of(prevZeroGross, prev2),
                hashes
        );
        assertEquals(100, report.totalScore());
        assertTrue(report.items().stream().anyMatch(i -> "NETO_NEGATIF".equals(i.category())));
        assertTrue(report.items().stream().anyMatch(i -> "LONJAKAN_BRUTO".equals(i.category())));
        assertTrue(report.items().stream().anyMatch(i -> "LEMBUR_EKSTREM".equals(i.category())));
        assertTrue(report.items().stream().anyMatch(i -> "DUPLIKASI_REKENING".equals(i.category())));
        assertTrue(report.items().stream().anyMatch(i -> "PERUBAHAN_JUMLAH_KARYAWAN".equals(i.category())));

        RiskReport clean = RiskScorer.score(11, List.of(otLow1, otLow2), null, null);
        assertEquals(0, clean.totalScore());
        assertTrue(clean.summaryNote().contains("Tidak ada"));

        assertEquals(0, RiskScorer.score(13, List.of(otLow1), List.of(), Map.of()).totalScore());

        RiskReport emptyPrev = RiskScorer.score(12, List.of(otLow1, prev2), List.of(prevZeroGross, prev2), Map.of());
        assertEquals(0, emptyPrev.totalScore());
    }

    @Test
    void scenarioSimulatorCalculatesHireAndRaiseDeterministically() {
        PayrollRules rules = TestRulesFactory.default2026(true);
        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateHire("X", 0, 5_000_000L, PtkpStatus.TK0, rules, 3, false));
        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateHire("X", 1, 0L, PtkpStatus.TK0, rules, 3, false));
        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateHire("X", 1, 5_000_000L, PtkpStatus.TK0, rules, 0, false));

        ScenarioResult hireNoThr = ScenarioSimulator.simulateHire("Tambah 2 Staff", 2, 8_000_000L, PtkpStatus.K0, rules, 3, false);
        ScenarioResult hireThr = ScenarioSimulator.simulateHire("Tambah 2 Staff THR", 2, 8_000_000L, PtkpStatus.K0, rules, 3, true);
        assertEquals(16_000_000L, hireNoThr.monthlyGross());
        assertEquals(16_000_000L, hireThr.projectedTotalCost() - hireNoThr.projectedTotalCost());

        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateSalaryRaise("R", null, BigDecimal.TEN, rules, 3));
        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateSalaryRaise("R", List.of(), BigDecimal.TEN, rules, 3));
        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateSalaryRaise("R", List.of(item(1, "EMP-1", 5_000_000L, 4_500_000L, 0L)), BigDecimal.TEN, rules, 0));
        assertThrows(ValidationException.class, () -> ScenarioSimulator.simulateSalaryRaise("R", List.of(item(1, "EMP-1", 5_000_000L, 4_500_000L, 0L)), null, rules, 3));

        PayrollItem noNpwpItem = new PayrollItem(
                2, 1, 2, "EMP-0002", "Tanpa NPWP", "Ops", "Staff", PtkpStatus.TK0, false,
                "BCA", "1234", "Holder", 10_000_000L, 10_000_000L, 0L, 0L, 9_000_000L, 10_000_000L, TaxMethod.TER,
                List.of()
        );
        ScenarioResult raise = ScenarioSimulator.simulateSalaryRaise(
                "Naik 10%",
                List.of(item(1, "EMP-0001", 10_000_000L, 9_000_000L, 0L), noNpwpItem),
                new BigDecimal("10"),
                rules,
                6
        );
        assertEquals(22_000_000L, raise.monthlyGross());
        assertEquals(raise.monthlyEmployerCost() * 6, raise.projectedTotalCost());
    }

    @Test
    void cacheRateLimiterMetricsAndInMemoryFeedbackWorkCorrectly() {
        MutableClock clock = new MutableClock("2026-12-14T10:00:00Z");
        AiResponseCache disabledCache = new AiResponseCache(clock, 0);
        disabledCache.put("k", "v");
        assertTrue(disabledCache.get("k").isEmpty());
        assertTrue(disabledCache.get(null).isEmpty());

        assertThrows(IllegalStateException.class, () -> AiResponseCache.cacheKey("BAD_ALGO", "copilot", "x"));
        AiResponseCache cache = new AiResponseCache(clock, 60);
        String key = AiResponseCache.cacheKey("copilot", "total gaji");
        assertTrue(cache.get(null).isEmpty());
        assertTrue(cache.get(key).isEmpty());
        cache.put(key, null);
        cache.put(null, "x");
        cache.put(key, "jawaban");
        assertEquals("jawaban", cache.get(key).orElseThrow());
        for (int i = 0; i < 260; i++) {
            cache.put("k" + i, "v" + i);
        }
        assertTrue(cache.size() <= 256);
        clock.advanceSeconds(65);
        assertTrue(cache.get("k259").isEmpty());
        cache.clear();
        assertEquals(0, cache.size());

        assertTrue(new AiRateLimiter(clock, 2, null).featureTogglesSnapshot().isEmpty());
        assertTrue(new AiRateLimiter(clock, 2, "   ").featureTogglesSnapshot().isEmpty());
        AiRateLimiter limiter = new AiRateLimiter(clock, 2, "copilot, ,risk");
        assertEquals(2, limiter.maxPerHour());
        assertTrue(limiter.isFeatureEnabled("copilot"));
        assertTrue(limiter.isFeatureEnabled(null));
        assertTrue(limiter.isFeatureEnabled(""));
        limiter.checkAndConsume(1, "copilot");
        clock.advanceSeconds(10);
        limiter.checkAndConsume(1, "risk");
        assertThrows(ValidationException.class, () -> limiter.checkAndConsume(1, "copilot"));
        clock.advanceSeconds(3605);
        limiter.checkAndConsume(1, "copilot");

        limiter.setFeatureEnabled(null, false);
        limiter.setFeatureEnabled(" ", false);
        limiter.setFeatureEnabled("risk", false);
        assertFalse(limiter.isFeatureEnabled("risk"));
        assertThrows(ValidationException.class, () -> limiter.checkAndConsume(2, "risk"));
        assertFalse(limiter.featureTogglesSnapshot().isEmpty());

        limiter.setKillSwitch(true);
        assertTrue(limiter.isKillSwitchActive());
        assertFalse(limiter.isFeatureEnabled("copilot"));
        assertThrows(ValidationException.class, () -> limiter.checkAndConsume(2, "copilot"));

        AiMetricsTracker metrics = new AiMetricsTracker();
        assertEquals(0L, metrics.averageLatencyMs());
        assertEquals(0, metrics.callsForFeature("copilot"));
        metrics.recordSuccess("copilot", 120L);
        metrics.recordSuccess(null, -5L);
        metrics.recordFailure();
        assertEquals(3, metrics.totalCalls());
        assertEquals(1, metrics.failedCalls());
        assertEquals(60L, metrics.averageLatencyMs());
        assertEquals(1, metrics.callsForFeature("copilot"));

        InMemoryAiFeedbackRepository fbRepo = new InMemoryAiFeedbackRepository();
        fbRepo.save(new AiFeedback(0, 1, "copilot", true, "Bagus", LocalDateTime.now(clock)));
        fbRepo.save(new AiFeedback(0, 2, "risk", false, "Kurang", LocalDateTime.now(clock)));
        assertEquals(1, fbRepo.findRecent(1).size());
        assertEquals(1, fbRepo.countHelpful(true));
        assertEquals(1, fbRepo.countHelpful(false));
    }

    private static PayrollItem item(int empId, String empNo, long gross, long net, long overtimeAmt) {
        return new PayrollItem(
                empId, 1, empId, empNo, "Karyawan " + empNo, "Ops", "Staff", PtkpStatus.TK0, true,
                "BCA", "1234", "Holder", gross, gross, 0L, 0L, net, gross, TaxMethod.TER,
                List.of(
                        new PayrollLine(0, 0, LineKind.EARNING, LineCode.BASIC, "Gaji", gross, true),
                        new PayrollLine(0, 0, LineKind.EARNING, LineCode.OVERTIME, "Lembur", overtimeAmt, true)
                )
        );
    }
}
