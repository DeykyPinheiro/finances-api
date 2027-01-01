package com.finances.treasury.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationItem;
import com.finances.treasury.domain.ReconciliationStatus;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TreasuryJpaEntitiesTest {

  @Test
  void convertsTreasuryAccountAndReconciliationEntities() {
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    UUID accountId = UUID.randomUUID();
    TreasuryAccount account =
        new TreasuryAccount(UUID.randomUUID(), entityId, accountId, TreasuryAccountKind.BANK, true);
    assertThat(TreasuryAccountJpaEntity.from(account).toDomain()).isEqualTo(account);

    ReconciliationItem item =
        new ReconciliationItem(
            1,
            "bank-row-1",
            LocalDate.of(2027, 1, 2),
            Money.brl("10.00"),
            UUID.randomUUID(),
            Money.brl("10.00"),
            ReconciliationStatus.MATCHED);
    Reconciliation reconciliation =
        new Reconciliation(
            UUID.randomUUID(),
            entityId,
            account.id(),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 1, 31),
            Money.brl("10.00"),
            Money.brl("10.00"),
            Money.brl("0.00"),
            "Conciliação sem diferença",
            "reconciliation-1",
            List.of(item));

    assertThat(ReconciliationJpaEntity.from(reconciliation).toDomain()).isEqualTo(reconciliation);
  }
}
