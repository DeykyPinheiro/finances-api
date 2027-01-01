package com.finances.treasury.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class JpaTreasuryAccountRepositoryTest {

  private final EntityManager entityManager = mock(EntityManager.class);
  private final JpaTreasuryAccountRepository repository =
      new JpaTreasuryAccountRepository(entityManager);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void queriesActiveAccountsAndLocksThemForReconciliation() {
    TreasuryAccount account =
        new TreasuryAccount(
            UUID.randomUUID(), entityId, UUID.randomUUID(), TreasuryAccountKind.BANK, true);
    TreasuryAccountJpaEntity entity = TreasuryAccountJpaEntity.from(account);
    TypedQuery<TreasuryAccountJpaEntity> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(TreasuryAccountJpaEntity.class)))
        .thenReturn(query);
    when(query.setParameter(eq("entity"), eq(entityId.value()))).thenReturn(query);
    when(query.setLockMode(LockModeType.PESSIMISTIC_WRITE)).thenReturn(query);
    when(query.getResultList()).thenReturn(List.of(entity));

    assertThat(repository.findActive(entityId)).containsExactly(account);
    assertThat(repository.lockActive(entityId)).containsExactly(account);
    verify(query).setLockMode(LockModeType.PESSIMISTIC_WRITE);
  }

  @Test
  void findsClassificationAndPersistsNewAccount() {
    TreasuryAccount account =
        new TreasuryAccount(
            UUID.randomUUID(), entityId, UUID.randomUUID(), TreasuryAccountKind.CASH, true);
    TreasuryAccountJpaEntity entity = TreasuryAccountJpaEntity.from(account);
    TypedQuery<TreasuryAccountJpaEntity> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(TreasuryAccountJpaEntity.class)))
        .thenReturn(query);
    when(query.setParameter(eq("entity"), eq(entityId.value()))).thenReturn(query);
    when(query.setParameter(eq("account"), eq(account.accountId()))).thenReturn(query);
    when(query.getResultStream()).thenReturn(Stream.of(entity));
    assertThat(repository.findByAccountId(entityId, account.accountId())).contains(account);

    assertThat(repository.add(account)).isEqualTo(account);
    verify(entityManager).persist(org.mockito.ArgumentMatchers.any(TreasuryAccountJpaEntity.class));
  }
}
