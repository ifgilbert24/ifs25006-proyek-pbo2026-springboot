package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.LineCode;
import org.delcom.ifs25006springbootpayroll.domain.entity.LineKind;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollLine;
import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollRun;
import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.model.YtdFigures;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Implementasi repositori run payroll dan snapshot slip gaji dalam memori.
 */
public class InMemoryPayrollRepository extends InMemoryRepository<PayrollRun> implements IPayrollRepository {

    private final AtomicInteger itemSeq = new AtomicInteger(0);
    private final AtomicInteger lineSeq = new AtomicInteger(0);
    private final Map<Integer, List<PayrollItem>> itemsByRun = new LinkedHashMap<>();

    @Override
    protected int getId(PayrollRun entity) {
        return entity.getId();
    }

    @Override
    protected void setId(PayrollRun entity, int id) {
        entity.setId(id);
    }

    @Override
    public synchronized PayrollRun save(PayrollRun entity) {
        if (entity.getId() > 0) {
            PayrollRun existing = findById(entity.getId()).orElse(null);
            if (existing != null && existing.getVersion() != entity.getVersion()) {
                throw new ConflictException("Data sudah diubah pengguna lain. Muat ulang lalu coba lagi.");
            }
            entity.incrementVersion();
        }
        return super.save(entity);
    }

    @Override
    public synchronized boolean deleteById(Integer id) {
        boolean removed = super.deleteById(id);
        if (removed) {
            itemsByRun.remove(id);
        }
        return removed;
    }

    @Override
    public Optional<PayrollRun> findByPeriod(int year, int month) {
        return findBy(r -> r.getPeriodYear() == year && r.getPeriodMonth() == month).stream().findFirst();
    }

    @Override
    public synchronized PayrollRun saveCalculatedRun(PayrollRun run, List<PayrollItem> items) {
        PayrollRun savedRun = save(run);
        List<PayrollItem> storedItems = new ArrayList<>();
        for (PayrollItem item : items) {
            int newItemId = itemSeq.incrementAndGet();
            List<PayrollLine> storedLines = new ArrayList<>();
            for (PayrollLine line : item.getLines()) {
                storedLines.add(new PayrollLine(
                        lineSeq.incrementAndGet(),
                        newItemId,
                        line.kind(),
                        line.code(),
                        line.label(),
                        line.amount(),
                        line.taxable()
                ));
            }
            PayrollItem copy = new PayrollItem(
                    newItemId,
                    savedRun.getId(),
                    item.getEmployeeId(),
                    item.getEmployeeNo(),
                    item.getEmployeeName(),
                    item.getDepartmentName(),
                    item.getPositionTitle(),
                    item.getPtkpStatus(),
                    item.isHasNpwp(),
                    item.getBankName(),
                    item.getBankAccountNo(),
                    item.getBankAccountHolder(),
                    item.getBasicSalary(),
                    item.getGrossIncome(),
                    item.getTotalDeductions(),
                    item.getPph21(),
                    item.getNetPay(),
                    item.getEmployerCost(),
                    item.getTaxMethod(),
                    storedLines
            );
            storedItems.add(copy);
        }
        itemsByRun.put(savedRun.getId(), storedItems);
        return savedRun;
    }

    @Override
    public synchronized List<PayrollItem> findItemsByRunId(int runId) {
        return List.copyOf(itemsByRun.getOrDefault(runId, List.of()));
    }

    @Override
    public synchronized Optional<PayrollItem> findItemById(int itemId) {
        return itemsByRun.values().stream()
                .flatMap(List::stream)
                .filter(i -> i.getId() == itemId)
                .findFirst();
    }

    @Override
    public synchronized List<PayrollItem> findPaidItemsByEmployeeId(int employeeId) {
        return findBy(r -> r.getStatus() == RunStatus.PAID).stream()
                .sorted(Comparator.comparingInt(PayrollRun::getPeriodYear)
                        .thenComparingInt(PayrollRun::getPeriodMonth).reversed())
                .flatMap(r -> itemsByRun.getOrDefault(r.getId(), List.of()).stream())
                .filter(i -> i.getEmployeeId() == employeeId)
                .toList();
    }

    @Override
    public synchronized YtdFigures findYtd(int employeeId, int year, int beforeMonth) {
        long taxableGross = 0L;
        long empJhtJp = 0L;
        long pph21Paid = 0L;
        List<PayrollRun> runs = findBy(r -> r.getPeriodYear() == year
                && r.getPeriodMonth() < beforeMonth
                && r.getStatus().isLocked());
        for (PayrollRun run : runs) {
            for (PayrollItem item : itemsByRun.getOrDefault(run.getId(), List.of())) {
                if (item.getEmployeeId() == employeeId) {
                    pph21Paid += item.getPph21();
                    for (PayrollLine line : item.getLines()) {
                        if ((line.kind() == LineKind.EARNING || line.kind() == LineKind.EMPLOYER_CONTRIBUTION)
                                && line.taxable()) {
                            taxableGross += line.amount();
                        } else if (line.code() == LineCode.ABSENCE) {
                            taxableGross -= line.amount();
                        } else if (line.code() == LineCode.BPJS_JHT_EMP || line.code() == LineCode.BPJS_JP_EMP) {
                            empJhtJp += line.amount();
                        }
                    }
                }
            }
        }
        return new YtdFigures(0, taxableGross, empJhtJp, pph21Paid);
    }

    @Override
    public Optional<PayrollRun> findLastApprovedOrPaidRun() {
        return findBy(r -> r.getStatus().isLocked()).stream()
                .max(Comparator.comparingInt(PayrollRun::getPeriodYear)
                        .thenComparingInt(PayrollRun::getPeriodMonth));
    }
}
