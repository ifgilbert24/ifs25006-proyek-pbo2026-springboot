package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.AttendanceRecord;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.EmployeeStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pengelolaan absensi bulanan, pengisian hadir penuh massal, dan impor CSV absensi.
 */
public class AttendanceUseCase {

    private final IAttendanceRepository attendanceRepository;
    private final IEmployeeRepository employeeRepository;
    private final IPayrollRepository payrollRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public AttendanceUseCase(
            IAttendanceRepository attendanceRepository,
            IEmployeeRepository employeeRepository,
            IPayrollRepository payrollRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
        this.payrollRepository = payrollRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<AttendanceRecord> listByPeriod(User actor, int year, int month) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        return attendanceRepository.findByPeriod(year, month);
    }

    public AttendanceRecord upsert(
            User actor,
            int employeeId,
            int year,
            int month,
            int presentDays,
            int sickDays,
            int leaveDays,
            int absentDays,
            BigDecimal overtimeWeekdayHours,
            BigDecimal overtimeRestdayHours
    ) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Optional<PayrollRun> run = ensureUnlocked(year, month);
        int maxDays = run.map(PayrollRun::getWorkingDays).orElseGet(() -> countWeekdays(year, month));
        AttendanceRecord candidate = attendanceRepository.findByEmployeeAndPeriod(employeeId, year, month)
                .map(existing -> {
                    existing.update(presentDays, sickDays, leaveDays, absentDays, overtimeWeekdayHours, overtimeRestdayHours);
                    return existing;
                })
                .orElseGet(() -> new AttendanceRecord(
                        0, employeeId, year, month,
                        presentDays, sickDays, leaveDays, absentDays, overtimeWeekdayHours, overtimeRestdayHours
                ));
        if (candidate.totalDays() > maxDays) {
            throw new ValidationException("Total hari absensi melebihi jumlah hari kerja (" + maxDays + ").");
        }
        AttendanceRecord saved = attendanceRepository.save(candidate);
        markStaleIfCalculated(actor, run);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ATTENDANCE_SAVED,
                "Attendance", String.valueOf(saved.getId()),
                "Menyimpan absensi karyawan #" + employeeId + " periode " + month + "/" + year);
        return saved;
    }

    public int fillFullPresence(User actor, int year, int month) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Optional<PayrollRun> run = ensureUnlocked(year, month);
        int workingDays = run.map(PayrollRun::getWorkingDays).orElseGet(() -> countWeekdays(year, month));
        YearMonth ym = YearMonth.of(year, month);
        Map<Integer, AttendanceRecord> existingByEmp = attendanceRepository.findByPeriod(year, month).stream()
                .collect(Collectors.toMap(AttendanceRecord::getEmployeeId, Function.identity()));
        int filled = 0;
        for (Employee emp : employeeRepository.findAll()) {
            if (emp.getStatus() == EmployeeStatus.ACTIVE
                    && !emp.getJoinDate().isAfter(ym.atEndOfMonth())
                    && !existingByEmp.containsKey(emp.getId())) {
                attendanceRepository.save(new AttendanceRecord(
                        0, emp.getId(), year, month, workingDays, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO
                ));
                filled++;
            }
        }
        if (filled > 0) {
            markStaleIfCalculated(actor, run);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ATTENDANCE_FILL_FULL,
                    "Attendance", month + "/" + year,
                    "Mengisi hadir penuh untuk " + filled + " karyawan pada periode " + month + "/" + year);
        }
        return filled;
    }

    public int importCsv(User actor, int year, int month, String csvContent) {
        UseCaseGuard.require(actor, Permission.MANAGE_ATTENDANCE_ADJUSTMENTS);
        Optional<PayrollRun> run = ensureUnlocked(year, month);
        if (csvContent == null || csvContent.isBlank()) {
            throw new ValidationException("Konten CSV absensi tidak boleh kosong.");
        }
        int maxDays = run.map(PayrollRun::getWorkingDays).orElseGet(() -> countWeekdays(year, month));
        Map<String, Employee> byNo = employeeRepository.findAll().stream()
                .collect(Collectors.toMap(Employee::getEmployeeNo, Function.identity()));
        int imported = 0;
        for (String rawLine : csvContent.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.toLowerCase().startsWith("no") || line.toLowerCase().startsWith("emp_")) {
                continue;
            }
            String[] cols = line.contains(";") ? line.split(";") : line.split(",");
            if (cols.length < 5) {
                throw new ValidationException("Format baris CSV harus: employeeNo;hadir;sakit;izin;alpha[;lemburKerja;lemburLibur].");
            }
            Employee emp = byNo.get(cols[0].trim());
            if (emp == null) {
                throw new EntityNotFoundException("Nomor karyawan pada CSV tidak ditemukan: " + cols[0].trim());
            }
            int present = Integer.parseInt(cols[1].trim());
            int sick = Integer.parseInt(cols[2].trim());
            int leave = Integer.parseInt(cols[3].trim());
            int absent = Integer.parseInt(cols[4].trim());
            BigDecimal wdOt = cols.length > 5 && !cols[5].isBlank() ? new BigDecimal(cols[5].trim()) : BigDecimal.ZERO;
            BigDecimal rdOt = cols.length > 6 && !cols[6].isBlank() ? new BigDecimal(cols[6].trim()) : BigDecimal.ZERO;
            AttendanceRecord rec = attendanceRepository.findByEmployeeAndPeriod(emp.getId(), year, month)
                    .map(existing -> {
                        existing.update(present, sick, leave, absent, wdOt, rdOt);
                        return existing;
                    })
                    .orElseGet(() -> new AttendanceRecord(0, emp.getId(), year, month, present, sick, leave, absent, wdOt, rdOt));
            if (rec.totalDays() > maxDays) {
                throw new ValidationException("Total hari absensi melebihi batas hari kerja untuk " + emp.getEmployeeNo());
            }
            attendanceRepository.save(rec);
            imported++;
        }
        if (imported > 0) {
            markStaleIfCalculated(actor, run);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.ATTENDANCE_IMPORTED,
                    "Attendance", month + "/" + year,
                    "Mengimpor " + imported + " baris absensi CSV periode " + month + "/" + year);
        }
        return imported;
    }

    public static int countWeekdays(int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        int count = 0;
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            DayOfWeek dow = LocalDate.of(year, month, day).getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                count++;
            }
        }
        return count;
    }

    private Optional<PayrollRun> ensureUnlocked(int year, int month) {
        Optional<PayrollRun> run = payrollRepository.findByPeriod(year, month);
        if (run.isPresent() && run.get().getStatus().isLocked()) {
            throw new InvalidStateException("Periode sudah dikunci dan tidak bisa diubah.");
        }
        return run;
    }

    private void markStaleIfCalculated(User actor, Optional<PayrollRun> runOpt) {
        if (runOpt.isPresent() && runOpt.get().getStatus() == RunStatus.CALCULATED) {
            PayrollRun run = runOpt.get();
            run.markStale();
            payrollRepository.save(run);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.RUN_MARKED_STALE,
                    "PayrollRun", String.valueOf(run.getId()),
                    "Run periode " + run.getPeriodMonth() + "/" + run.getPeriodYear() + " ditandai usang karena perubahan absensi");
        }
    }
}
