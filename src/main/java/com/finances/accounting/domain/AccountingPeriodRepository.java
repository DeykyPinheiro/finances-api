package com.finances.accounting.domain;

import com.finances.FinancialEntityId;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface AccountingPeriodRepository {

  Optional<AccountingPeriod> find(FinancialEntityId entityId, YearMonth period);

  List<AccountingPeriod> findAll(FinancialEntityId entityId);

  AccountingPeriod save(AccountingPeriod accountingPeriod);
}
