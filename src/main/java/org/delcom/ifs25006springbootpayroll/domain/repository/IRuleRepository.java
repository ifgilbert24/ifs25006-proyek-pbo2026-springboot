package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.PayrollRules;
import org.delcom.ifs25006springbootpayroll.domain.model.RuleEntry;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;

import java.time.LocalDate;
import java.util.List;

/**
 * Kontrak repositori aturan tarif, batas, dan tabel TER berversi.
 */
public interface IRuleRepository {

    PayrollRules loadRules(LocalDate asOf);

    List<RuleEntry> findAllRules();

    List<TerRate> findTerRates(String category, LocalDate asOf);

    void saveRuleVersion(RuleEntry entry);
}
