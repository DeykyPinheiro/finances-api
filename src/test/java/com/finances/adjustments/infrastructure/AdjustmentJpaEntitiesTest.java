package com.finances.adjustments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentReversal;
import com.finances.adjustments.domain.AdjustmentType;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdjustmentJpaEntitiesTest {

  @Test
  void mapsAdjustmentAndPartialReversalWithoutChangingTheOriginal() {
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    UUID adjustmentId = UUID.randomUUID();
    Adjustment adjustment =
        new Adjustment(
            adjustmentId,
            entityId,
            UUID.randomUUID(),
            AdjustmentType.PENALTY,
            Money.brl("25.00"),
            LocalDate.of(2027, 1, 10),
            "Multa",
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            "penalty-1");
    AdjustmentReversal reversal =
        new AdjustmentReversal(
            UUID.randomUUID(),
            entityId,
            adjustmentId,
            Money.brl("10.00"),
            LocalDate.of(2027, 1, 12),
            "Estorno parcial",
            UUID.randomUUID(),
            "reverse-1");

    assertThat(AdjustmentJpaEntity.from(adjustment).toDomain()).isEqualTo(adjustment);
    assertThat(AdjustmentReversalJpaEntity.from(reversal).toDomain()).isEqualTo(reversal);
  }
}
