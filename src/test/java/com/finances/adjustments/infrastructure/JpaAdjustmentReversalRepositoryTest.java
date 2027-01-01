package com.finances.adjustments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.AdjustmentReversal;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class JpaAdjustmentReversalRepositoryTest {

  private final EntityManager entityManager = mock(EntityManager.class);
  private final JpaAdjustmentReversalRepository repository =
      new JpaAdjustmentReversalRepository(entityManager);

  @Test
  void findsIdempotentReversalAndPersistsIt() {
    AdjustmentReversal reversal = reversal();
    TypedQuery<AdjustmentReversalJpaEntity> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(AdjustmentReversalJpaEntity.class)))
        .thenReturn(query);
    when(query.setParameter(eq("entity"), eq(reversal.entityId().value()))).thenReturn(query);
    when(query.setParameter(eq("key"), eq(reversal.idempotencyKey()))).thenReturn(query);
    when(query.getResultStream()).thenReturn(Stream.of(AdjustmentReversalJpaEntity.from(reversal)));

    assertThat(repository.findByIdempotencyKey(reversal.entityId(), reversal.idempotencyKey()))
        .contains(reversal);
    repository.add(reversal);
    verify(entityManager)
        .persist(org.mockito.ArgumentMatchers.any(AdjustmentReversalJpaEntity.class));
  }

  private static AdjustmentReversal reversal() {
    return new AdjustmentReversal(
        UUID.randomUUID(),
        new FinancialEntityId(UUID.randomUUID()),
        UUID.randomUUID(),
        Money.brl("4.00"),
        LocalDate.of(2027, 1, 10),
        "Estorno parcial",
        UUID.randomUUID(),
        "reverse-repository");
  }
}
