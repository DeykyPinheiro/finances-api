package com.finances.obligation.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.domain.Obligation;
import com.finances.obligation.domain.ObligationDirection;
import com.finances.obligation.domain.ObligationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ObligationJpaEntityTest {

  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void mapsOpenAndCancelledObligationRoundTrip() {
    LocalDate accrual = LocalDate.of(2026, 12, 1);
    LocalDate due = LocalDate.of(2026, 12, 20);
    Obligation obligation =
        Obligation.create(
                new Obligation.Metadata(
                    UUID.randomUUID(),
                    entityId,
                    ObligationDirection.PAYABLE,
                    "Aluguel",
                    UUID.randomUUID(),
                    accrual,
                    due),
                Money.brl("1200.00"),
                "k1")
            .applyAdjustment(Money.brl("50.00"))
            .recordSettlement(Money.brl("250.00"), LocalDate.of(2026, 12, 10));

    Obligation restored = ObligationJpaEntity.from(obligation).toDomain();
    assertThat(restored.id()).isEqualTo(obligation.id());
    assertThat(restored.currentTotal()).isEqualTo(Money.brl("1250.00"));
    assertThat(restored.pendingBalance()).isEqualTo(Money.brl("1000.00"));
    assertThat(restored.lastSettlementDate()).contains(LocalDate.of(2026, 12, 10));
    assertThat(restored.cancellation()).isEmpty();

    Obligation cancelled =
        Obligation.create(
                new Obligation.Metadata(
                    UUID.randomUUID(),
                    entityId,
                    ObligationDirection.RECEIVABLE,
                    "Projeto",
                    null,
                    accrual,
                    due),
                Money.brl("500.00"),
                "k2")
            .cancel(Instant.parse("2026-12-05T12:00:00Z"), "Cancelado pelo cliente");

    Obligation restoredCancelled = ObligationJpaEntity.from(cancelled).toDomain();
    assertThat(restoredCancelled.statusAt(due)).isEqualTo(ObligationStatus.CANCELLED);
    assertThat(restoredCancelled.cancellation())
        .contains(
            new Obligation.Cancellation(
                Instant.parse("2026-12-05T12:00:00Z"), "Cancelado pelo cliente"));
  }
}
