package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.OpeningBalance;

import java.util.Optional;

/**
 * Kontrak repositori saldo awal tahun berjalan karyawan migrasi.
 */
public interface IOpeningBalanceRepository extends IRepository<OpeningBalance, Integer> {

    Optional<OpeningBalance> findByEmployeeAndYear(int employeeId, int year);
}
