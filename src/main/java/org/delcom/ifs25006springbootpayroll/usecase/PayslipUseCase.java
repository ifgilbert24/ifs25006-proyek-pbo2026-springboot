package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdSummary;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pengambilan slip gaji karyawan dan ringkasan penghasilan tahun berjalan.
 */
public class PayslipUseCase {

    public record PayslipEntry(PayrollRun run, PayrollItem item) {
    }

    private final IPayrollRepository payrollRepository;
    private final IEmployeeRepository employeeRepository;

    public PayslipUseCase(IPayrollRepository payrollRepository, IEmployeeRepository employeeRepository) {
        this.payrollRepository = payrollRepository;
        this.employeeRepository = employeeRepository;
    }

    public List<PayslipEntry> mySlips(User actor) {
        UseCaseGuard.require(actor, Permission.VIEW_OWN_PAYSLIP);
        Optional<Employee> empOpt = employeeRepository.findByUserId(actor.getId());
        if (empOpt.isEmpty()) {
            return List.of();
        }
        List<PayslipEntry> entries = new ArrayList<>();
        for (PayrollItem item : payrollRepository.findPaidItemsByEmployeeId(empOpt.get().getId())) {
            PayrollRun run = payrollRepository.findById(item.getRunId()).orElseThrow();
            entries.add(new PayslipEntry(run, item));
        }
        return entries;
    }

    public PayslipEntry slip(User actor, int itemId) {
        PayrollItem item = payrollRepository.findItemById(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Slip gaji tidak ditemukan."));
        if (actor == null || !actor.isActive()) {
            throw new EntityNotFoundException("Slip gaji tidak ditemukan.");
        }
        PayrollRun run = payrollRepository.findById(item.getRunId()).orElseThrow();
        if (actor.getRole().can(Permission.VIEW_ANY_PAYSLIP)) {
            return new PayslipEntry(run, item);
        }
        Optional<Employee> empOpt = employeeRepository.findByUserId(actor.getId());
        if (empOpt.isPresent() && empOpt.get().getId() == item.getEmployeeId() && run.getStatus() == RunStatus.PAID) {
            return new PayslipEntry(run, item);
        }
        throw new EntityNotFoundException("Slip gaji tidak ditemukan.");
    }

    public YtdSummary ytdSummary(User actor, int year) {
        UseCaseGuard.require(actor, Permission.VIEW_OWN_PAYSLIP);
        List<PayslipEntry> entries = mySlips(actor).stream()
                .filter(e -> e.run().getPeriodYear() == year)
                .toList();
        long gross = 0L;
        long pph = 0L;
        long bpjsEmp = 0L;
        long net = 0L;
        for (PayslipEntry e : entries) {
            gross += e.item().getGrossIncome();
            pph += e.item().getPph21();
            net += e.item().getNetPay();
            for (PayrollLine line : e.item().getLines()) {
                if (line.code() == LineCode.BPJS_KES_EMP
                        || line.code() == LineCode.BPJS_JHT_EMP
                        || line.code() == LineCode.BPJS_JP_EMP) {
                    bpjsEmp += line.amount();
                }
            }
        }
        return new YtdSummary(year, entries.size(), gross, pph, bpjsEmp, net);
    }
}
