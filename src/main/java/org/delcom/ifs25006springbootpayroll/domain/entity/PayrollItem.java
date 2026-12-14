package org.delcom.ifs25006springbootpayroll.domain.entity;

import java.util.List;

/**
 * Snapshot slip gaji seorang karyawan pada satu run payroll.
 */
public class PayrollItem {

    private int id;
    private int runId;
    private final int employeeId;
    private final String employeeNo;
    private final String employeeName;
    private final String departmentName;
    private final String positionTitle;
    private final PtkpStatus ptkpStatus;
    private final boolean hasNpwp;
    private final String bankName;
    private final String bankAccountNo;
    private final String bankAccountHolder;
    private final long basicSalary;
    private final long grossIncome;
    private final long totalDeductions;
    private final long pph21;
    private final long netPay;
    private final long employerCost;
    private final TaxMethod taxMethod;
    private final List<PayrollLine> lines;

    public PayrollItem(
            int id,
            int runId,
            int employeeId,
            String employeeNo,
            String employeeName,
            String departmentName,
            String positionTitle,
            PtkpStatus ptkpStatus,
            boolean hasNpwp,
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            long basicSalary,
            long grossIncome,
            long totalDeductions,
            long pph21,
            long netPay,
            long employerCost,
            TaxMethod taxMethod,
            List<PayrollLine> lines
    ) {
        this.id = id;
        this.runId = runId;
        this.employeeId = employeeId;
        this.employeeNo = employeeNo;
        this.employeeName = employeeName;
        this.departmentName = departmentName;
        this.positionTitle = positionTitle;
        this.ptkpStatus = ptkpStatus;
        this.hasNpwp = hasNpwp;
        this.bankName = bankName;
        this.bankAccountNo = bankAccountNo;
        this.bankAccountHolder = bankAccountHolder;
        this.basicSalary = basicSalary;
        this.grossIncome = grossIncome;
        this.totalDeductions = totalDeductions;
        this.pph21 = pph21;
        this.netPay = netPay;
        this.employerCost = employerCost;
        this.taxMethod = taxMethod;
        this.lines = List.copyOf(lines);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getRunId() {
        return runId;
    }

    public void setRunId(int runId) {
        this.runId = runId;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public String getEmployeeNo() {
        return employeeNo;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public String getPositionTitle() {
        return positionTitle;
    }

    public PtkpStatus getPtkpStatus() {
        return ptkpStatus;
    }

    public boolean isHasNpwp() {
        return hasNpwp;
    }

    public String getBankName() {
        return bankName;
    }

    public String getBankAccountNo() {
        return bankAccountNo;
    }

    public String getBankAccountHolder() {
        return bankAccountHolder;
    }

    public long getBasicSalary() {
        return basicSalary;
    }

    public long getGrossIncome() {
        return grossIncome;
    }

    public long getTotalDeductions() {
        return totalDeductions;
    }

    public long getPph21() {
        return pph21;
    }

    public long getNetPay() {
        return netPay;
    }

    public long getEmployerCost() {
        return employerCost;
    }

    public TaxMethod getTaxMethod() {
        return taxMethod;
    }

    public List<PayrollLine> getLines() {
        return lines;
    }
}
