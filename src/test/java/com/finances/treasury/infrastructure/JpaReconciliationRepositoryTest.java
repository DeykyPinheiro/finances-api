package com.finances.treasury.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class JpaReconciliationRepositoryTest {

  private final EntityManager entityManager = mock(EntityManager.class);
  private final ReconciliationRepository repository =
      new JpaReconciliationRepository(entityManager);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void findsReconciliationsAndAddsImmutableSnapshot() {
    Reconciliation reconciliation = reconciliation();
    ReconciliationJpaEntity entity = ReconciliationJpaEntity.from(reconciliation);
    TypedQuery<ReconciliationJpaEntity> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(ReconciliationJpaEntity.class)))
        .thenReturn(query);
    when(query.setParameter(eq("entity"), eq(entityId.value()))).thenReturn(query);
    when(query.setParameter(eq("key"), eq("recon-key"))).thenReturn(query);
    when(query.setParameter(eq("account"), eq(reconciliation.treasuryAccountId())))
        .thenReturn(query);
    when(query.getResultStream()).thenReturn(Stream.of(entity));
    when(query.getResultList()).thenReturn(List.of(entity));

    assertThat(repository.findByIdempotencyKey(entityId, "recon-key")).contains(reconciliation);
    assertThat(repository.findByAccount(entityId, reconciliation.treasuryAccountId()))
        .containsExactly(reconciliation);
    assertThat(repository.add(reconciliation)).isEqualTo(reconciliation);
    verify(entityManager).persist(org.mockito.ArgumentMatchers.any(ReconciliationJpaEntity.class));
  }

  private Reconciliation reconciliation() {
    return new Reconciliation(
        UUID.randomUUID(),
        entityId,
        UUID.randomUUID(),
        LocalDate.of(2027, 1, 1),
        LocalDate.of(2027, 1, 31),
        Money.brl("12.00"),
        Money.brl("10.00"),
        Money.brl("2.00"),
        "Difference investigation",
        "recon-key",
        List.of());
  }
}
