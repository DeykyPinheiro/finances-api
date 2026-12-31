package com.finances.obligation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ObligationDomainTest {

  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final LocalDate accrual = LocalDate.of(2026, 12, 1);
  private final LocalDate due = LocalDate.of(2026, 12, 20);

  private Obligation.Metadata metadata(ObligationDirection direction, String description) {
    return new Obligation.Metadata(
        UUID.randomUUID(), entityId, direction, description, UUID.randomUUID(), accrual, due);
  }

  @Test
  void derivesStatusesAcrossAdjustmentsAndSettlements() {
    Obligation created =
        Obligation.create(
            metadata(ObligationDirection.PAYABLE, "Aluguel"), Money.brl("1000.00"), "k1");

    assertThat(created.statusAt(due)).isEqualTo(ObligationStatus.OPEN);
    assertThat(created.statusAt(due.plusDays(1))).isEqualTo(ObligationStatus.OVERDUE);
    assertThat(created.currentTotal()).isEqualTo(Money.brl("1000.00"));
    assertThat(created.pendingBalance()).isEqualTo(Money.brl("1000.00"));

    Obligation adjusted = created.applyAdjustment(Money.brl("-100.00"));
    assertThat(adjusted.originalAmount()).isEqualTo(Money.brl("1000.00"));
    assertThat(adjusted.adjustmentAmount()).isEqualTo(Money.brl("-100.00"));
    assertThat(adjusted.currentTotal()).isEqualTo(Money.brl("900.00"));

    Obligation partial = adjusted.recordSettlement(Money.brl("400.00"), LocalDate.of(2026, 12, 15));
    assertThat(partial.statusAt(due)).isEqualTo(ObligationStatus.PARTIALLY_SETTLED);
    assertThat(partial.statusAt(due.plusDays(1))).isEqualTo(ObligationStatus.OVERDUE);
    assertThat(partial.pendingBalance()).isEqualTo(Money.brl("500.00"));
    assertThat(partial.lastSettlementDate()).contains(LocalDate.of(2026, 12, 15));

    assertThatThrownBy(() -> partial.applyAdjustment(Money.brl("-501.00")))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> created.applyAdjustment(Money.brl("-1000.00")))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> partial.recordSettlement(Money.brl("500.01"), due))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> partial.recordSettlement(Money.brl("0.00"), due))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> partial.cancel(Instant.EPOCH, "Cancelar parcial"))
        .isInstanceOf(ObligationException.class);

    Obligation settled = partial.recordSettlement(Money.brl("500.00"), due);
    assertThat(settled.statusAt(due.plusDays(10))).isEqualTo(ObligationStatus.SETTLED);
    assertThat(settled.pendingBalance()).isEqualTo(Money.brl("0.00"));
  }

  @Test
  void cancelsAndValidatesInvariants() {
    Obligation obligation =
        Obligation.create(
            metadata(ObligationDirection.RECEIVABLE, "Serviço"), Money.brl("200.00"), "k2");

    assertThatThrownBy(() -> obligation.cancel(Instant.EPOCH, " "))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> obligation.cancel(Instant.EPOCH, "a".repeat(256)))
        .isInstanceOf(ObligationException.class);

    Obligation cancelled = obligation.cancel(Instant.EPOCH, "Desistência");
    assertThat(cancelled.statusAt(due.plusDays(5))).isEqualTo(ObligationStatus.CANCELLED);
    assertThat(cancelled.cancellation()).isPresent();
    assertThatThrownBy(() -> cancelled.cancel(Instant.EPOCH, "Novamente"))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> cancelled.applyAdjustment(Money.brl("10.00")))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(() -> cancelled.recordSettlement(Money.brl("10.00"), due))
        .isInstanceOf(ObligationException.class);

    assertThatThrownBy(
            () ->
                Obligation.create(
                    metadata(ObligationDirection.PAYABLE, " "), Money.brl("10.00"), "k3"))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                Obligation.create(
                    metadata(ObligationDirection.PAYABLE, "Zero"), Money.brl("0.00"), "k4"))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                Obligation.create(
                    metadata(ObligationDirection.PAYABLE, "Sem chave"), Money.brl("10.00"), ""))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                Obligation.reconstitute(
                    metadata(ObligationDirection.PAYABLE, "Inválida"),
                    new Obligation.Amounts(
                        Money.brl("10.00"), Money.brl("0.00"), Money.brl("-1.00"), null),
                    null,
                    "k5"))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                Obligation.reconstitute(
                    metadata(ObligationDirection.PAYABLE, "Acima"),
                    new Obligation.Amounts(
                        Money.brl("10.00"), Money.brl("0.00"), Money.brl("11.00"), null),
                    null,
                    "k6"))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                Obligation.reconstitute(
                    metadata(ObligationDirection.PAYABLE, "Total zero"),
                    new Obligation.Amounts(
                        Money.brl("10.00"), Money.brl("-10.00"), Money.brl("0.00"), null),
                    null,
                    "k-total-zero"))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                Obligation.reconstitute(
                    metadata(ObligationDirection.PAYABLE, "Data ausente"),
                    new Obligation.Amounts(
                        Money.brl("10.00"), Money.brl("0.00"), Money.brl("1.00"), null),
                    null,
                    "k-date-missing"))
        .isInstanceOf(ObligationException.class);
  }
}
