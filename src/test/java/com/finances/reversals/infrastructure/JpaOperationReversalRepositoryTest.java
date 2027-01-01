package com.finances.reversals.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.reversals.domain.OperationReversal;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class JpaOperationReversalRepositoryTest {

  private final EntityManager entityManager = mock(EntityManager.class);
  private final JpaOperationReversalRepository repository =
      new JpaOperationReversalRepository(entityManager);

  @Test
  void findsReversalsByKeyAndOperationAndPersistsThem() {
    OperationReversal reversal = reversal();
    TypedQuery<OperationReversalJpaEntity> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(OperationReversalJpaEntity.class)))
        .thenReturn(query);
    when(query.setParameter(eq("entity"), eq(reversal.entityId().value()))).thenReturn(query);
    when(query.setParameter(eq("value"), eq(reversal.idempotencyKey()))).thenReturn(query);
    when(query.getResultStream())
        .thenAnswer(invocation -> Stream.of(OperationReversalJpaEntity.from(reversal)));

    assertThat(repository.findByIdempotencyKey(reversal.entityId(), reversal.idempotencyKey()))
        .contains(reversal);
    when(query.setParameter(eq("value"), eq(reversal.operationId()))).thenReturn(query);
    assertThat(repository.findByOperationId(reversal.entityId(), reversal.operationId()))
        .contains(reversal);
    repository.add(reversal);
    verify(entityManager)
        .persist(org.mockito.ArgumentMatchers.any(OperationReversalJpaEntity.class));
  }

  private static OperationReversal reversal() {
    return new OperationReversal(
        UUID.randomUUID(),
        new FinancialEntityId(UUID.randomUUID()),
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        LocalDate.of(2027, 1, 10),
        "Lançamento incorreto",
        "reverse-repository");
  }
}
