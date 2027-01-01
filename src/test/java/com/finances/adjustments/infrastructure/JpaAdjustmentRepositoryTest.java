package com.finances.adjustments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class JpaAdjustmentRepositoryTest {

  private final EntityManager entityManager = mock(EntityManager.class);
  private final JpaAdjustmentRepository repository = new JpaAdjustmentRepository(entityManager);

  @Test
  void scopesPessimisticLookupToTheFinancialEntity() {
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    UUID adjustmentId = UUID.randomUUID();
    when(entityManager.find(
            AdjustmentJpaEntity.class, adjustmentId, LockModeType.PESSIMISTIC_WRITE))
        .thenReturn(null);
    assertThat(repository.findByIdForUpdate(entityId, adjustmentId)).isEmpty();

    Adjustment otherEntity = adjustment(new FinancialEntityId(UUID.randomUUID()), adjustmentId);
    when(entityManager.find(
            AdjustmentJpaEntity.class, adjustmentId, LockModeType.PESSIMISTIC_WRITE))
        .thenReturn(AdjustmentJpaEntity.from(otherEntity));
    assertThat(repository.findByIdForUpdate(entityId, adjustmentId)).isEmpty();

    Adjustment expected = adjustment(entityId, adjustmentId);
    when(entityManager.find(
            AdjustmentJpaEntity.class, adjustmentId, LockModeType.PESSIMISTIC_WRITE))
        .thenReturn(AdjustmentJpaEntity.from(expected));
    assertThat(repository.findByIdForUpdate(entityId, adjustmentId)).contains(expected);
  }

  @Test
  void sumsReversalAmountsInTheAdjustmentCurrency() {
    TypedQuery<BigDecimal> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(BigDecimal.class))).thenReturn(query);
    when(query.setParameter(eq("entity"), any())).thenReturn(query);
    when(query.setParameter(eq("adjustment"), any())).thenReturn(query);
    when(query.getSingleResult()).thenReturn(new BigDecimal("12.00"));

    Money reversed =
        repository.totalReversed(
            new FinancialEntityId(UUID.randomUUID()),
            UUID.randomUUID(),
            Money.zero(Money.brl("0.00").currency()));

    assertThat(reversed).isEqualTo(Money.brl("12.00"));
  }

  @Test
  void findsByIdempotencyKeyAndPersistsAdjustments() {
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    Adjustment adjustment = adjustment(entityId, UUID.randomUUID());
    AdjustmentJpaEntity entity = AdjustmentJpaEntity.from(adjustment);
    TypedQuery<AdjustmentJpaEntity> query = mock(TypedQuery.class);
    when(entityManager.createQuery(anyString(), eq(AdjustmentJpaEntity.class))).thenReturn(query);
    when(query.setParameter(eq("entity"), eq(entityId.value()))).thenReturn(query);
    when(query.setParameter(eq("key"), eq(adjustment.idempotencyKey()))).thenReturn(query);
    when(query.getResultStream()).thenReturn(Stream.of(entity));

    assertThat(repository.findByIdempotencyKey(entityId, adjustment.idempotencyKey()))
        .contains(adjustment);
    repository.add(adjustment);
    verify(entityManager).persist(org.mockito.ArgumentMatchers.any(AdjustmentJpaEntity.class));
  }

  private static Adjustment adjustment(FinancialEntityId entityId, UUID id) {
    return new Adjustment(
        id,
        entityId,
        UUID.randomUUID(),
        AdjustmentType.PENALTY,
        Money.brl("12.00"),
        LocalDate.of(2027, 1, 10),
        "Multa",
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        "penalty-repository");
  }
}
