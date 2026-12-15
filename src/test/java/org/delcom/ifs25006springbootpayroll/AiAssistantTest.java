package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAuditRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ForbiddenException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AdjustmentDraft;
import org.delcom.ifs25006springbootpayroll.domain.model.AiHealthStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.AiRequest;
import org.delcom.ifs25006springbootpayroll.domain.model.AiResponse;
import org.delcom.ifs25006springbootpayroll.domain.model.AttendanceDraft;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import org.delcom.ifs25006springbootpayroll.domain.service.AiPromptSanitizer;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipUseCase;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiAssistantTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneId.of("Asia/Jakarta"));

    @Test
    void sanitizerMasksNikNpwpAndBankAccountPreservingSalaryAmounts() {
        assertEquals("", AiPromptSanitizer.sanitize(null));
        String raw = "NIK 3174010101900001 NPWP 123456789012345 Rekening: 1234567890 bonus 15000000";
        String clean = AiPromptSanitizer.sanitize(raw);
        assertFalse(clean.contains("3174010101900001"));
        assertFalse(clean.contains("123456789012345"));
        assertFalse(clean.contains("1234567890"));
        assertTrue(clean.contains("[ID-DISAMARKAN]"));
        assertTrue(clean.contains("[REKENING-DISAMARKAN]"));
        assertTrue(clean.contains("15000000"));
    }

    @Test
    void aiAssistantCoversAnalysisPayslipParsingAuditAndRules() {
        InMemoryPayrollRepository payrollRepo = new InMemoryPayrollRepository();
        InMemoryEmployeeRepository empRepo = new InMemoryEmployeeRepository();
        InMemoryAuditRepository auditRepo = new InMemoryAuditRepository();
        PayslipUseCase payslipUseCase = new PayslipUseCase(payrollRepo, empRepo);
        PayrollPresenter presenter = new PayrollPresenter();
        StubGateway gateway = new StubGateway();
        AiAssistantUseCase ai = new AiAssistantUseCase(
                gateway, payrollRepo, payslipUseCase, auditRepo, presenter, new ObjectMapper(), FIXED_CLOCK
        );

        assertTrue(ai.isAvailable());
        gateway.enabled = false;
        assertFalse(ai.isAvailable());
        gateway.enabled = true;

        User hr = new User(1, "rina.hr", "h", "Rina HR", Role.HR, null, true, false, 0, null, LocalDateTime.now(FIXED_CLOCK));
        User admin = new User(2, "admin", "h", "Admin", Role.ADMIN, null, true, false, 0, null, LocalDateTime.now(FIXED_CLOCK));
        User empUser = new User(3, "sari", "h", "Sari", Role.EMPLOYEE, null, true, false, 0, null, LocalDateTime.now(FIXED_CLOCK));

        Employee emp = empRepo.save(new Employee(
                0, "EMP-0001", empUser.getId(), "Sari Dewi", 1, "Staff", EmploymentType.TETAP,
                LocalDate.of(2025, 1, 1), null, EmployeeStatus.ACTIVE, PtkpStatus.TK0,
                true, "123456789012345", "3174010101900001", "BCA", "9876543210", "Sari Dewi",
                true, true, true, 1, 0, LocalDateTime.now(FIXED_CLOCK), LocalDateTime.now(FIXED_CLOCK)
        ));

        PayrollRun prevZero = payrollRepo.save(new PayrollRun(
                0, 2026, 9, RunStatus.PAID, 22, 1, 1, LocalDateTime.now(FIXED_CLOCK), 2, LocalDateTime.now(FIXED_CLOCK),
                2, LocalDateTime.now(FIXED_CLOCK), null, LocalDate.of(2026, 9, 30),
                0L, 0L, 0L, 0L, 0L, 0, LocalDateTime.now(FIXED_CLOCK)
        ));
        PayrollRun emptyRun = payrollRepo.save(new PayrollRun(
                0, 2026, 10, RunStatus.DRAFT, 22, 1, null, null, null, null, null, null, null,
                LocalDate.of(2026, 10, 31), 0L, 0L, 0L, 0L, 0L, 0, LocalDateTime.now(FIXED_CLOCK)
        ));
        PayrollRun paidPrev = payrollRepo.save(new PayrollRun(
                0, 2026, 11, RunStatus.PAID, 22, 1, 1, LocalDateTime.now(FIXED_CLOCK), 2, LocalDateTime.now(FIXED_CLOCK),
                2, LocalDateTime.now(FIXED_CLOCK), null, LocalDate.of(2026, 11, 30),
                10_000_000L, 500_000L, 500_000L, 9_000_000L, 10_500_000L, 0, LocalDateTime.now(FIXED_CLOCK)
        ));
        PayrollRun currRun = payrollRepo.save(new PayrollRun(
                0, 2026, 12, RunStatus.CALCULATED, 22, 1, 1, LocalDateTime.now(FIXED_CLOCK), null, null,
                null, null, null, LocalDate.of(2026, 12, 31),
                12_000_000L, 1_000_000L, 1_000_000L, 10_000_000L, 12_500_000L, 0, LocalDateTime.now(FIXED_CLOCK)
        ));
        payrollRepo.saveCalculatedRun(prevZero, List.of(new PayrollItem(
                0, prevZero.getId(), emp.getId(), "EMP-0001", "Sari Dewi", "Ops", "Staff",
                PtkpStatus.TK0, true, "BCA", "9876543210", "Sari Dewi",
                5_000_000L, 5_000_000L, 0L, 0L, 5_000_000L, 5_200_000L, TaxMethod.TER,
                List.of(new PayrollLine(0, 0, LineKind.EARNING, LineCode.BASIC, "Gaji Pokok", 5_000_000L, true))
        )));
        payrollRepo.saveCalculatedRun(currRun, List.of(new PayrollItem(
                0, currRun.getId(), emp.getId(), "EMP-0001", "Sari Dewi", "Ops", "Staff",
                PtkpStatus.TK0, false, "BCA", "9876543210", "Sari Dewi",
                5_000_000L, 5_000_000L, 6_000_000L, 0L, -1_000_000L, 5_200_000L, TaxMethod.ANNUAL,
                List.of(new PayrollLine(0, 0, LineKind.EARNING, LineCode.BASIC, "Gaji Pokok", 5_000_000L, true))
        )));

        assertThrows(ForbiddenException.class, () -> ai.analyzePayrollRun(admin, currRun.getId()));
        assertThrows(EntityNotFoundException.class, () -> ai.analyzePayrollRun(hr, 9999));
        assertThrows(ValidationException.class, () -> ai.analyzePayrollRun(hr, emptyRun.getId()));

        gateway.nextReply = "Analisis OK";
        assertEquals("Analisis OK", ai.analyzePayrollRun(hr, currRun.getId()));
        assertTrue(gateway.lastUser.contains("EMP-0001"));
        assertTrue(gateway.lastUser.contains("Perubahan total neto"));
        assertFalse(gateway.lastUser.contains("3174010101900001"));

        // Run dengan nol selisih & tanpa net negatif
        assertEquals("Analisis OK", ai.analyzePayrollRun(hr, prevZero.getId()));
        assertTrue(gateway.lastUser.contains("Tidak ada indikator anomali kritis"));

        // Run dengan previous.totalNet == 0
        PayrollItem zeroItem = payrollRepo.findItemsByRunId(prevZero.getId()).getFirst();
        assertEquals("Analisis OK", ai.explainPayslip(hr, zeroItem.getId()));
        assertFalse(gateway.lastUser.contains("9876543210"));

        // Covers paidPrev null branch when analyzing paidPrev directly vs prevZero (totalNet=0)
        payrollRepo.saveCalculatedRun(paidPrev, List.of(new PayrollItem(
                0, paidPrev.getId(), emp.getId(), "EMP-0001", "Sari Dewi", "Ops", "Staff",
                PtkpStatus.TK0, true, "BCA", "9876543210", "Sari Dewi",
                10_000_000L, 10_000_000L, 500_000L, 500_000L, 9_000_000L, 10_500_000L, TaxMethod.TER,
                List.of(new PayrollLine(0, 0, LineKind.EARNING, LineCode.BASIC, "Gaji Pokok", 10_000_000L, true))
        )));
        assertEquals("Analisis OK", ai.analyzePayrollRun(hr, paidPrev.getId()));
        PayrollItem currItem = payrollRepo.findItemsByRunId(currRun.getId()).getFirst();
        assertEquals("Analisis OK", ai.explainPayslip(hr, currItem.getId()));

        // Parse attendance notes
        assertThrows(ValidationException.class, () -> ai.parseAttendanceNotes(hr, null));
        assertThrows(ValidationException.class, () -> ai.parseAttendanceNotes(hr, "   "));
        gateway.nextReply = "tidak ada array";
        assertThrows(ValidationException.class, () -> ai.parseAttendanceNotes(hr, "EMP-0001 hadir 20"));
        gateway.nextReply = "[broken-json]";
        assertThrows(ValidationException.class, () -> ai.parseAttendanceNotes(hr, "EMP-0001 hadir 20"));

        gateway.nextReply = "```json\n[{\"employeeNo\":\"EMP-0001\",\"presentDays\":20,\"sickDays\":1,"
                + "\"leaveDays\":1,\"absentDays\":0,\"overtimeWeekdayHours\":3.5,\"overtimeRestdayHours\":\"bad\"},"
                + "{\"employeeNo\":\"EMP-0002\",\"presentDays\":21,\"sickDays\":0,"
                + "\"leaveDays\":0,\"absentDays\":1,\"overtimeWeekdayHours\":\"2.5\",\"overtimeRestdayHours\":1.0}]\n```";
        List<AttendanceDraft> attDrafts = ai.parseAttendanceNotes(hr, "EMP-0001 hadir 20 NIK 3174010101900001");
        assertEquals(2, attDrafts.size());
        assertEquals(new BigDecimal("3.5"), attDrafts.getFirst().overtimeWeekdayHours());
        assertEquals(BigDecimal.ZERO, attDrafts.getFirst().overtimeRestdayHours());
        assertEquals(new BigDecimal("2.5"), attDrafts.get(1).overtimeWeekdayHours());

        // Parse adjustment notes
        assertThrows(ValidationException.class, () -> ai.parseAdjustmentNotes(hr, null));
        assertThrows(ValidationException.class, () -> ai.parseAdjustmentNotes(hr, " "));
        gateway.nextReply = "[invalid";
        assertThrows(ValidationException.class, () -> ai.parseAdjustmentNotes(hr, "Bonus"));
        gateway.nextReply = "[broken]";
        assertThrows(ValidationException.class, () -> ai.parseAdjustmentNotes(hr, "Bonus"));

        gateway.nextReply = "[{\"employeeNo\":\"EMP-0001\",\"kind\":\"EARNING\",\"name\":\"Bonus\",\"amount\":1500000,\"taxable\":true,\"note\":\"OK\"},"
                + "{\"employeeNo\":\"EMP-0002\",\"kind\":\"DEDUCTION\",\"name\":\"Kasbon\",\"amount\":250000,\"taxable\":false,\"note\":\"Cicilan\"}]";
        List<AdjustmentDraft> adjDrafts = ai.parseAdjustmentNotes(hr, "Bonus 1500000");
        assertEquals(2, adjDrafts.size());
        assertEquals(AdjustmentKind.EARNING, adjDrafts.get(0).kind());
        assertEquals(AdjustmentKind.DEDUCTION, adjDrafts.get(1).kind());

        // Summarize audit logs
        assertThrows(ValidationException.class, () -> ai.summarizeAuditLogs(admin, null));
        assertThrows(ValidationException.class, () -> ai.summarizeAuditLogs(admin, List.of()));
        List<AuditLog> manyLogs = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            manyLogs.add(new AuditLog(i + 1, 1, "Rina", AuditAction.ATTENDANCE_SAVED, "Attendance",
                    String.valueOf(i), "NIK 3174010101900001", LocalDateTime.now(FIXED_CLOCK)));
        }
        gateway.nextReply = "Ringkasan audit selesai.";
        assertEquals("Ringkasan audit selesai.", ai.summarizeAuditLogs(admin, manyLogs));
        assertFalse(gateway.lastUser.contains("3174010101900001"));

        // Explain rule impact
        assertThrows(ValidationException.class, () -> ai.explainRuleImpact(admin, null, "100", "200"));
        assertThrows(ValidationException.class, () -> ai.explainRuleImpact(admin, " ", "100", "200"));
        assertThrows(ValidationException.class, () -> ai.explainRuleImpact(admin, "BPJS_KES_CAP", "12000000", null));
        assertThrows(ValidationException.class, () -> ai.explainRuleImpact(admin, "BPJS_KES_CAP", "12000000", " "));
        gateway.nextReply = "Dampak simulasi selesai.";
        assertEquals("Dampak simulasi selesai.", ai.explainRuleImpact(admin, "BPJS_KES_CAP", null, "15000000"));
        assertEquals("Dampak simulasi selesai.", ai.explainRuleImpact(admin, "BPJS_KES_CAP", "12000000", "15000000"));

        assertTrue(auditRepo.count(new AuditFilter(null, null, null, AuditAction.AI_ASSIST_USED)) >= 6);
    }

    private static final class StubGateway implements IAiGateway {
        boolean enabled = true;
        String nextReply = "OK";
        String lastUser = "";

        @Override
        public boolean isEnabled() {
            return enabled;
        }

        @Override
        public AiResponse complete(AiRequest request) {
            this.lastUser = request.messages().getLast().content();
            return new AiResponse(nextReply, 10, 10, 5L);
        }

        @Override
        public AiResponse stream(AiRequest request, java.util.function.Consumer<String> onToken) {
            AiResponse resp = complete(request);
            onToken.accept(resp.content());
            return resp;
        }

        @Override
        public AiHealthStatus statusSummary() {
            return health();
        }

        @Override
        public AiHealthStatus health() {
            return new AiHealthStatus(enabled, enabled, true, "stub", 5L, "OK");
        }
    }
}
