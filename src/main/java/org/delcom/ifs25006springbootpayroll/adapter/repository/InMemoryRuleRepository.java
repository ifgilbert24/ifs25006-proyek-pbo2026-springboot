package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Implementasi repositori aturan payroll dan tabel TER dalam memori untuk unit test.
 */
public class InMemoryRuleRepository implements IRuleRepository {

    private final List<RuleEntry> entries = new ArrayList<>(RuleSeed.defaultEntries());
    private final List<TerRate> terRates = new ArrayList<>(TerSeedData.allRates());

    @Override
    public synchronized PayrollRules loadRules(LocalDate asOf) {
        Map<String, List<TerRate>> terMap = terRates.stream()
                .filter(t -> !t.effectiveFrom().isAfter(asOf))
                .collect(Collectors.groupingBy(TerRate::category));
        return RuleAssembler.assemble(asOf, entries, terMap);
    }

    @Override
    public synchronized List<RuleEntry> findAllRules() {
        return entries.stream()
                .sorted(Comparator.comparing(RuleEntry::code)
                        .thenComparing(RuleEntry::effectiveFrom).reversed())
                .toList();
    }

    @Override
    public synchronized List<TerRate> findTerRates(String category, LocalDate asOf) {
        return terRates.stream()
                .filter(t -> t.category().equals(category) && !t.effectiveFrom().isAfter(asOf))
                .sorted(Comparator.comparingLong(TerRate::lowerBound))
                .toList();
    }

    @Override
    public synchronized void saveRuleVersion(RuleEntry entry) {
        entries.removeIf(e -> e.code().equals(entry.code()) && e.effectiveFrom().equals(entry.effectiveFrom()));
        entries.add(entry);
    }
}
