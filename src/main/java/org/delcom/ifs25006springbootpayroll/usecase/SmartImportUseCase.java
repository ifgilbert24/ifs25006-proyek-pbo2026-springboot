package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AttendanceDraft;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Impor pintar absensi dari CSV berheader beragam atau catatan teks bebas dengan validasi domain baris per baris.
 */
public class SmartImportUseCase {

    public record ImportPreviewRow(AttendanceDraft draft, boolean valid, String errorReason) {
    }

    private final AiSupport aiSupport;
    private final IEmployeeRepository employeeRepository;
    private final ObjectMapper objectMapper;

    public SmartImportUseCase(
            AiSupport aiSupport,
            IEmployeeRepository employeeRepository,
            ObjectMapper objectMapper
    ) {
        this.aiSupport = aiSupport;
        this.employeeRepository = employeeRepository;
        this.objectMapper = objectMapper;
    }

    public List<ImportPreviewRow> preview(User actor, String rawInput) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        if (rawInput == null || rawInput.isBlank()) {
            throw new ValidationException("Masukan impor tidak boleh kosong.");
        }
        String trimmed = rawInput.trim();
        List<AttendanceDraft> drafts = tryParseFlexibleCsv(trimmed);
        if (drafts.isEmpty()) {
            AiSupport.AiCallResult res = aiSupport.callCached(
                    actor,
                    "import",
                    "Ekstrak data absensi ke JSON object dengan key 'rows' berisi array: "
                            + "{\"rows\":[{\"employeeNo\":\"EMP-0001\",\"presentDays\":22,\"sickDays\":0,"
                            + "\"leaveDays\":0,\"absentDays\":0,\"overtimeWeekdayHours\":0,\"overtimeRestdayHours\":0}]}.",
                    trimmed,
                    true,
                    "AttendanceRecord",
                    null,
                    "Ekstrak impor pintar absensi"
            );
            drafts = parseAiRows(res.content());
        }
        return validateDrafts(drafts);
    }

    private List<ImportPreviewRow> validateDrafts(List<AttendanceDraft> drafts) {
        Map<String, Employee> byNo = new HashMap<>();
        for (Employee emp : employeeRepository.search(new EmployeeFilter(null, null, EmployeeStatus.ACTIVE), 0, 500)) {
            byNo.put(emp.getEmployeeNo().toUpperCase(Locale.ROOT), emp);
        }
        List<ImportPreviewRow> rows = new ArrayList<>();
        for (AttendanceDraft d : drafts) {
            String no = d.employeeNo().trim().toUpperCase(Locale.ROOT);
            int minDays = Math.min(Math.min(d.presentDays(), d.sickDays()), Math.min(d.leaveDays(), d.absentDays()));
            if (!byNo.containsKey(no)) {
                rows.add(new ImportPreviewRow(d, false, "Nomor karyawan tidak ditemukan atau nonaktif."));
            } else if (minDays < 0) {
                rows.add(new ImportPreviewRow(d, false, "Jumlah hari tidak boleh negatif."));
            } else {
                rows.add(new ImportPreviewRow(
                        new AttendanceDraft(no, d.presentDays(), d.sickDays(), d.leaveDays(), d.absentDays(),
                                d.overtimeWeekdayHours(), d.overtimeRestdayHours()),
                        true,
                        "Siap diterapkan"
                ));
            }
        }
        return rows;
    }

    private List<AttendanceDraft> tryParseFlexibleCsv(String input) {
        String[] lines = input.split("\\r?\\n");
        if (lines.length < 2) {
            return List.of();
        }
        String sep = lines[0].contains(";") ? ";" : ",";
        String[] headers = lines[0].split(sep, -1);
        int empIdx = findHeader(headers, "emp", "nomor", "no_karyawan", "nik_pegawai");
        int presIdx = findHeader(headers, "hadir", "present");
        if (empIdx < 0 || presIdx < 0) {
            return List.of();
        }
        int sickIdx = findHeader(headers, "sakit", "sick");
        int leaveIdx = findHeader(headers, "izin", "cuti", "leave");
        int absIdx = findHeader(headers, "alpha", "absent", "mangkir");
        int otWIdx = findHeader(headers, "lembur_kerja", "ot_kerja", "weekday");
        int otRIdx = findHeader(headers, "lembur_libur", "ot_libur", "restday");

        List<AttendanceDraft> out = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            String[] cols = lines[i].split(sep, -1);
            if (empIdx >= cols.length || presIdx >= cols.length) {
                continue;
            }
            out.add(new AttendanceDraft(
                    cols[empIdx].trim(),
                    parseInt(cols, presIdx),
                    parseInt(cols, sickIdx),
                    parseInt(cols, leaveIdx),
                    parseInt(cols, absIdx),
                    parseDec(cols, otWIdx),
                    parseDec(cols, otRIdx)
            ));
        }
        return out;
    }

    private List<AttendanceDraft> parseAiRows(String raw) {
        String trimmed = raw.trim();
        String json = trimmed.startsWith("[") ? "{\"rows\":" + trimmed + "}" : trimmed;
        try {
            JsonNode node = objectMapper.readTree(json);
            JsonNode arr = node.path("rows");
            List<AttendanceDraft> list = new ArrayList<>();
            for (JsonNode n : arr.values()) {
                list.add(new AttendanceDraft(
                        n.path("employeeNo").asString("").trim(),
                        n.path("presentDays").asInt(0),
                        n.path("sickDays").asInt(0),
                        n.path("leaveDays").asInt(0),
                        n.path("absentDays").asInt(0),
                        new BigDecimal(n.path("overtimeWeekdayHours").asString("0")),
                        new BigDecimal(n.path("overtimeRestdayHours").asString("0"))
                ));
            }
            return list;
        } catch (Exception ex) {
            throw new ValidationException("Format hasil impor pintar tidak dapat dibaca.");
        }
    }

    private static int findHeader(String[] headers, String... aliases) {
        for (int i = 0; i < headers.length; i++) {
            String h = headers[i].trim().toLowerCase(Locale.ROOT).replace(" ", "_");
            for (String alias : aliases) {
                if (h.contains(alias)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static int parseInt(String[] cols, int idx) {
        if (idx < 0 || idx >= cols.length || cols[idx].isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(cols[idx].trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static BigDecimal parseDec(String[] cols, int idx) {
        if (idx < 0 || idx >= cols.length || cols[idx].isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(cols[idx].trim().replace(',', '.'));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
