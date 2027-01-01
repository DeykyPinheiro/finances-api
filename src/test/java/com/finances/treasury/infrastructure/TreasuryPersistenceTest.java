package com.finances.treasury.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationItem;
import com.finances.treasury.domain.ReconciliationRepository;
import com.finances.treasury.domain.ReconciliationStatus;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@Import({JpaTreasuryAccountRepository.class, JpaReconciliationRepository.class})
@ActiveProfiles("test")
class TreasuryPersistenceTest {

  @Autowired private TreasuryAccountRepository accountRepository;
  @Autowired private ReconciliationRepository reconciliationRepository;
  @Autowired private EntityManager entityManager;

  @Test
  void persistsAndReloadsAccountAndReconciliationItems() {
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    TreasuryAccount account =
        accountRepository.add(
            TreasuryAccount.create(entityId, UUID.randomUUID(), TreasuryAccountKind.BANK));
    Reconciliation reconciliation =
        new Reconciliation(
            UUID.randomUUID(),
            entityId,
            account.id(),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 1, 31),
            Money.brl("20.00"),
            Money.brl("18.00"),
            Money.brl("2.00"),
            "Tarifa a investigar",
            "persistent-reconciliation",
            List.of(
                new ReconciliationItem(
                    1,
                    "statement-line-1",
                    LocalDate.of(2027, 1, 15),
                    Money.brl("20.00"),
                    UUID.randomUUID(),
                    Money.brl("20.00"),
                    ReconciliationStatus.MATCHED)));
    reconciliationRepository.add(reconciliation);
    entityManager.flush();
    entityManager.clear();

    assertThat(accountRepository.findByAccountId(entityId, account.accountId())).contains(account);
    assertThat(reconciliationRepository.findByIdempotencyKey(entityId, "persistent-reconciliation"))
        .contains(reconciliation);
  }
}
