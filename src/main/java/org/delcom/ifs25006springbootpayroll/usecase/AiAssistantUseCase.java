package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AdjustmentDraft;
import org.delcom.ifs25006springbootpayroll.domain.model.AttendanceDraft;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.service.AiPromptSanitizer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Orkestrasi fitur asisten AI yang bersifat saran, bebas PII, dan tercatat pada audit log.
 */
public class AiAssistantUseCase {

    private final IAiGateway aiGateway;
    private final IPayrollRepository payrollRepository;
    private final PayslipUseCase payslipUseCase;
    private final IAuditRepository auditRepository;
    private final PayrollPresenter presenter;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public AiAssistantUseCase(
            IAiGateway aiGateway,
            IPayrollRepository payrollRepository,
            PayslipUseCase payslipUseCase,
            IAuditRepository auditRepository,
            PayrollPresenter presenter,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.aiGateway = aiGateway;
        this.payrollRepository = payrollRepository;
        this.payslipUseCase = payslipUseCase;
        this.auditRepository = auditRepository;
        this.presenter = presenter;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public boolean isAvailable() {
        return aiGateway.isEnabled();
    }

    public String analyzePayrollRun(User actor, int runId) {
        UseCaseGuard.require(actor, Permission.VIEW_PAYROLL_RESULTS);
        PayrollRun run = payrollRepository.findById(runId)
                .orElseThrow(() -> new EntityNotFoundException("Run payroll tidak ditemukan."));
        List<PayrollItem> items = payrollRepository.findItemsByRunId(runId);
        if (items.isEmpty()) {
            throw new ValidationException("Run belum memiliki hasil perhitungan untuk dianalisis.");
        }

        int currentKey = run.getPeriodYear() * 12 + run.getPeriodMonth();
        PayrollRun previous = payrollRepository.findAll().stream()
                .filter(r -> r.getId() != runId && (r.getPeriodYear() * 12 + r.getPeriodMonth()) < currentKey)
                .max(Comparator.comparingInt(r -> r.getPeriodYear() * 12 + r.getPeriodMonth()))
                .orElse(null);

        StringBuilder flags = new StringBuilder();
        for (PayrollItem item : items) {
            if (item.getNetPay() < 0) {
                flags.append("- ").append(item.getEmployeeNo()).append(": gaji bersih negatif (")
                        .append(presenter.rupiah(item.getNetPay())).append(")\n");
            }
        }
        if (previous != null && previous.getTotalNet() > 0) {
            long diffPct = ((run.getTotalNet() - previous.getTotalNet()) * 100L) / previous.getTotalNet();
            flags.append("- Perubahan total neto vs periode sebelumnya: ").append(diffPct).append("%\n");
        }
        if (flags.isEmpty()) {
            flags.append("- Tidak ada indikator anomali kritis.\n");
        }

        String prompt = "Periode: " + presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth())
                + "\nStatus: " + presenter.statusLabel(run.getStatus())
                + "\nJumlah karyawan: " + items.size()
                + "\nTotal Bruto: " + presenter.rupiah(run.getTotalGross())
                + "\nTotal Potongan: " + presenter.rupiah(run.getTotalDeductions())
                + "\nTotal PPh 21: " + presenter.rupiah(run.getTotalPph21())
                + "\nTotal Neto: " + presenter.rupiah(run.getTotalNet())
                + "\nTotal Biaya Perusahaan: " + presenter.rupiah(run.getTotalEmployerCost())
                + "\nCatatan deteksi awal:\n" + flags;

        String result = aiGateway.complete(
                "Anda adalah auditor payroll Indonesia. Berikan ringkasan eksekutif singkat dan poin pemeriksaan "
                        + "untuk Finance dalam Bahasa Indonesia baku sebelum persetujuan.",
                AiPromptSanitizer.sanitize(prompt)
        );
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                "PayrollRun", String.valueOf(runId), "Analisis anomali run");
        return result;
    }

    public String explainPayslip(User actor, int itemId) {
        PayslipUseCase.PayslipEntry entry = payslipUseCase.slip(actor, itemId);
        PayrollRun run = entry.run();
        PayrollItem item = entry.item();

        StringBuilder linesText = new StringBuilder();
        for (PayrollLine line : item.getLines()) {
            linesText.append("- ").append(line.kind()).append(" | ").append(line.label())
                    .append(": ").append(presenter.rupiah(line.amount())).append("\n");
        }

        String prompt = "Periode: " + presenter.periodLabel(run.getPeriodYear(), run.getPeriodMonth())
                + "\nStatus PTKP: " + item.getPtkpStatus().label()
                + "\nPunya NPWP: " + (item.isHasNpwp() ? "Ya" : "Tidak")
                + "\nMetode Pajak: " + presenter.taxMethodLabel(item.getTaxMethod())
                + "\nBruto: " + presenter.rupiah(item.getGrossIncome())
                + "\nTotal Potongan: " + presenter.rupiah(item.getTotalDeductions())
                + "\nPPh 21: " + presenter.rupiah(item.getPph21())
                + "\nGaji Bersih: " + presenter.rupiah(item.getNetPay())
                + "\nRincian baris:\n" + linesText;

        String result = aiGateway.complete(
                "Jelaskan slip gaji karyawan Indonesia ini secara ramah, akurat, dan singkat dalam Bahasa Indonesia "
                        + "berdasarkan data yang diberikan tanpa mengarang angka baru.",
                AiPromptSanitizer.sanitize(prompt)
        );
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                "PayrollItem", String.valueOf(itemId), "Penjelasan slip gaji");
        return result;
    }

    public List<AttendanceDraft> parseAttendanceNotes(User actor, String rawNotes) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        if (rawNotes == null || rawNotes.isBlank()) {
            throw new ValidationException("Catatan absensi tidak boleh kosong.");
        }
        String sanitized = AiPromptSanitizer.sanitize(rawNotes.trim());
        String response = aiGateway.complete(
                "Ekstrak catatan absensi ke JSON array saja tanpa teks tambahan dengan format: "
                        + "[{\"employeeNo\":\"EMP-0001\",\"presentDays\":20,\"sickDays\":0,"
                        + "\"leaveDays\":0,\"absentDays\":0,\"overtimeWeekdayHours\":0,\"overtimeRestdayHours\":0}].",
                sanitized
        );

        List<AttendanceDraft> drafts = parseAttendanceJson(extractJsonArray(response));
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                "AttendanceRecord", null, "Ekstrak catatan absensi (" + drafts.size() + " baris)");
        return drafts;
    }

    public List<AdjustmentDraft> parseAdjustmentNotes(User actor, String rawNotes) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        if (rawNotes == null || rawNotes.isBlank()) {
            throw new ValidationException("Catatan penyesuaian tidak boleh kosong.");
        }
        String sanitized = AiPromptSanitizer.sanitize(rawNotes.trim());
        String response = aiGateway.complete(
                "Ekstrak catatan penyesuaian payroll ke JSON array saja tanpa teks tambahan dengan format: "
                        + "[{\"employeeNo\":\"EMP-0001\",\"kind\":\"EARNING\",\"name\":\"Bonus\","
                        + "\"amount\":1000000,\"taxable\":true,\"note\":\"\"}]. Nilai kind hanya EARNING atau DEDUCTION.",
                sanitized
        );

        List<AdjustmentDraft> drafts = parseAdjustmentJson(extractJsonArray(response));
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                "Adjustment", null, "Ekstrak catatan penyesuaian (" + drafts.size() + " baris)");
        return drafts;
    }

    public String summarizeAuditLogs(User actor, List<AuditLog> logs) {
        UseCaseGuard.require(actor, Permission.VIEW_AUDIT_LOG);
        if (logs == null || logs.isEmpty()) {
            throw new ValidationException("Tidak ada data audit untuk diringkas.");
        }

        Map<AuditAction, Integer> counts = new EnumMap<>(AuditAction.class);
        StringBuilder details = new StringBuilder();
        int shown = 0;
        for (AuditLog log : logs) {
            counts.merge(log.action(), 1, Integer::sum);
            if (shown < 30) {
                details.append("- ").append(presenter.dateTime(log.createdAt()))
                        .append(" | ").append(log.actorName())
                        .append(" | ").append(log.action())
                        .append(" | ").append(AiPromptSanitizer.sanitize(log.detail()))
                        .append("\n");
                shown++;
            }
        }

        String prompt = "Total log diperiksa: " + logs.size()
                + "\nFrekuensi per aksi: " + counts
                + "\nSampel log:\n" + details;

        String result = aiGateway.complete(
                "Ringkas aktivitas audit sistem penggajian ini dalam Bahasa Indonesia baku, soroti aktivitas berisiko atau penting.",
                prompt
        );
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                "AuditLog", null, "Ringkasan " + logs.size() + " baris audit");
        return result;
    }

    public String explainRuleImpact(User actor, String ruleCode, String oldValue, String newValue) {
        UseCaseGuard.require(actor, Permission.VIEW_RULES);
        if (ruleCode == null || ruleCode.isBlank() || newValue == null || newValue.isBlank()) {
            throw new ValidationException("Kode aturan dan nilai baru wajib diisi.");
        }
        String prompt = "Kode Aturan: " + ruleCode.trim()
                + "\nNilai Saat Ini: " + (oldValue == null ? "-" : oldValue.trim())
                + "\nUsulan Nilai Baru: " + newValue.trim();

        String result = aiGateway.complete(
                "Jelaskan secara singkat dampak perubahan parameter aturan penggajian Indonesia ini terhadap take-home pay karyawan, biaya perusahaan, dan kepatuhan.",
                AiPromptSanitizer.sanitize(prompt)
        );
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                "PayrollRules", ruleCode.trim(), "Simulasi dampak aturan");
        return result;
    }

    private String extractJsonArray(String text) {
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        if (start < 0 || end < start) {
            throw new ValidationException("AI tidak mengembalikan daftar JSON yang valid.");
        }
        return text.substring(start, end + 1);
    }

    private List<AttendanceDraft> parseAttendanceJson(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            List<AttendanceDraft> drafts = new ArrayList<>();
            for (JsonNode node : root.values()) {
                drafts.add(new AttendanceDraft(
                        node.path("employeeNo").asString("").trim(),
                        node.path("presentDays").asInt(0),
                        node.path("sickDays").asInt(0),
                        node.path("leaveDays").asInt(0),
                        node.path("absentDays").asInt(0),
                        parseDecimal(node.path("overtimeWeekdayHours")),
                        parseDecimal(node.path("overtimeRestdayHours"))
                ));
            }
            return drafts;
        } catch (Exception ex) {
            throw new ValidationException("Gagal membaca format JSON absensi dari AI.");
        }
    }

    private List<AdjustmentDraft> parseAdjustmentJson(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            List<AdjustmentDraft> drafts = new ArrayList<>();
            for (JsonNode node : root.values()) {
                String kindRaw = node.path("kind").asString("EARNING").trim().toUpperCase();
                AdjustmentKind kind = "DEDUCTION".equals(kindRaw) ? AdjustmentKind.DEDUCTION : AdjustmentKind.EARNING;
                drafts.add(new AdjustmentDraft(
                        node.path("employeeNo").asString("").trim(),
                        kind,
                        node.path("name").asString("").trim(),
                        node.path("amount").asLong(0L),
                        node.path("taxable").asBoolean(true),
                        node.path("note").asString("").trim()
                ));
            }
            return drafts;
        } catch (Exception ex) {
            throw new ValidationException("Gagal membaca format JSON penyesuaian dari AI.");
        }
    }

    private BigDecimal parseDecimal(JsonNode node) {
        if (node.isNumber()) {
            return node.decimalValue();
        }
        try {
            return new BigDecimal(node.asString("0"));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
