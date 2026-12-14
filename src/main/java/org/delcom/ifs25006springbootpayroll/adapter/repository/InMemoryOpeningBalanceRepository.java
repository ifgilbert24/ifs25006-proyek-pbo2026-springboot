package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;
import org.delcom.ifs25006springbootpayroll.domain.repository.IOpeningBalanceRepository;

import java.util.Optional;

/**
 * Implementasi repositori saldo awal tahun berjalan dalam memori.
 */
public class InMemoryOpeningBalanceRepository extends InMemoryRepository<OpeningBalance>
        implements IOpeningBalanceRepository {

    @Override
    protected int getId(OpeningBalance entity) {
        return entity.getId();
    }

    @Override
    protected void setId(OpeningBalance entity, int id) {
        entity.setId(id);
    }

    @Override
    public Optional<OpeningBalance> findByEmployeeAndYear(int employeeId, int year) {
        return findBy(o -> o.getEmployeeId() == employeeId && o.getYear() == year).stream().findFirst();
    }
}
