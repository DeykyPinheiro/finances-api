package com.finances.treasury.domain;

import com.finances.FinancialEntityId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TreasuryAccountRepository {
  Optional<TreasuryAccount> findByAccountId(FinancialEntityId entityId, UUID accountId);

  List<TreasuryAccount> findActive(FinancialEntityId entityId);

  List<TreasuryAccount> lockActive(FinancialEntityId entityId);

  TreasuryAccount add(TreasuryAccount account);
}
