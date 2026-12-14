package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.Department;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmploymentType;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.PtkpStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generator pratinjau dan penyimpan data contoh departemen, karyawan, serta absensi berbantuan AI.
 */
public class SampleDataUseCase {

    public record SampleEmployeeDraft(
            String fullName,
            String department,
            String positionTitle,
            PtkpStatus ptkpStatus,
            long basicSalary,
            String bankName
    ) {
    }

    private final AiSupport aiSupport;
    private final DepartmentUseCase departmentUseCase;
    private final EmployeeUseCase employeeUseCase;
    private final AttendanceUseCase attendanceUseCase;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public SampleDataUseCase(
            AiSupport aiSupport,
            DepartmentUseCase departmentUseCase,
            EmployeeUseCase employeeUseCase,
            AttendanceUseCase attendanceUseCase,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.aiSupport = aiSupport;
        this.departmentUseCase = departmentUseCase;
        this.employeeUseCase = employeeUseCase;
        this.attendanceUseCase = attendanceUseCase;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public List<SampleEmployeeDraft> generatePreview(User actor, int count, String contextHint) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        UseCaseGuard.require(actor, Permission.MANAGE_DEPARTMENTS);
        if (count < 1 || count > 15) {
            throw new ValidationException("Jumlah data contoh harus antara 1 sampai 15.");
        }
        String note = (contextHint == null || contextHint.isBlank()) ? "Perusahaan umum Indonesia" : contextHint.trim();
        String systemPrompt = "Buat tepat " + count + " data karyawan contoh Indonesia realistis untuk aplikasi payroll. "
                + "Kembalikan JSON object valid saja tanpa teks lain dengan format: "
                + "{\"rows\":[{\"fullName\":\"Budi Santoso\",\"department\":\"Teknologi\",\"positionTitle\":\"Software Engineer\","
                + "\"ptkpStatus\":\"TK0\",\"basicSalary\":9500000,\"bankName\":\"BCA\"}]}. "
                + "Nilai ptkpStatus harus salah satu dari TK0, TK1, TK2, TK3, K0, K1, K2, K3. "
                + "basicSalary bilangan bulat rupiah antara 5000000 dan 25000000.";
        String userPrompt = "Jumlah karyawan: " + count + "\nKonteks perusahaan: " + note;

        AiSupport.AiCallResult res = aiSupport.callCached(
                actor,
                "import",
                systemPrompt,
                userPrompt,
                true,
                "Employee",
                null,
                "Buat pratinjau data contoh (" + count + " karyawan)"
        );
        return parseRows(res.content(), count);
    }

    public int saveSamples(User actor, List<SampleEmployeeDraft> drafts, boolean fillCurrentAttendance) {
        UseCaseGuard.require(actor, Permission.EDIT_EMPLOYEES);
        UseCaseGuard.require(actor, Permission.MANAGE_DEPARTMENTS);
        if (drafts == null || drafts.isEmpty()) {
            throw new ValidationException("Daftar pratinjau data contoh kosong.");
        }

        Map<String, Integer> deptIds = new HashMap<>();
        for (Department dept : departmentUseCase.listAll()) {
            deptIds.put(dept.getName().trim().toLowerCase(Locale.ROOT), dept.getId());
        }

        LocalDate joinDate = LocalDate.now(clock).minusMonths(6);
        int seq = 1;
        for (SampleEmployeeDraft d : drafts) {
            String deptName = d.department().trim();
            String deptKey = deptName.toLowerCase(Locale.ROOT);
            Integer deptId = deptIds.get(deptKey);
            if (deptId == null) {
                deptId = departmentUseCase.create(actor, deptName).getId();
                deptIds.put(deptKey, deptId);
            }
            String suffix = String.format("%04d", seq);
            String nik = "317101010190" + suffix;
            String npwp = "01234567890" + suffix;
            String accNo = "100000" + suffix;
            employeeUseCase.create(actor, new EmployeeUseCase.EmployeeDraft(
                    d.fullName(),
                    deptId,
                    d.positionTitle(),
                    EmploymentType.TETAP,
                    joinDate,
                    null,
                    d.ptkpStatus(),
                    true,
                    npwp,
                    nik,
                    d.bankName(),
                    accNo,
                    d.fullName(),
                    true,
                    true,
                    true,
                    1,
                    d.basicSalary(),
                    List.of(),
                    false,
                    null
            ));
            seq++;
        }

        if (fillCurrentAttendance) {
            YearMonth ym = YearMonth.now(clock);
            attendanceUseCase.fillFullPresence(actor, ym.getYear(), ym.getMonthValue());
        }
        return drafts.size();
    }

    private List<SampleEmployeeDraft> parseRows(String raw, int maxCount) {
        String trimmed = raw.trim();
        String json = trimmed.startsWith("[") ? "{\"rows\":" + trimmed + "}" : trimmed;
        List<SampleEmployeeDraft> list = new ArrayList<>();
        try {
            JsonNode node = objectMapper.readTree(json);
            JsonNode arr = node.path("rows");
            int idx = 1;
            for (JsonNode n : arr.values()) {
                if (list.size() >= maxCount) {
                    break;
                }
                long salary = Math.max(3_500_000L, n.path("basicSalary").asLong(0L));
                list.add(new SampleEmployeeDraft(
                        orDefault(n.path("fullName").asString(""), "Karyawan Contoh " + idx),
                        orDefault(n.path("department").asString(""), "Operasional"),
                        orDefault(n.path("positionTitle").asString(""), "Staf"),
                        parsePtkp(n.path("ptkpStatus").asString("TK0")),
                        salary,
                        orDefault(n.path("bankName").asString(""), "BCA")
                ));
                idx++;
            }
        } catch (Exception ex) {
            throw new ValidationException("Format data contoh dari AI tidak dapat dibaca.");
        }
        if (list.isEmpty()) {
            throw new ValidationException("AI tidak mengembalikan data contoh yang valid.");
        }
        return list;
    }

    private static String orDefault(String value, String fallback) {
        return value.isBlank() ? fallback : value.trim();
    }

    private static PtkpStatus parsePtkp(String raw) {
        try {
            return PtkpStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT).replace("/", ""));
        } catch (IllegalArgumentException ex) {
            return PtkpStatus.TK0;
        }
    }
}
