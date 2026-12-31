package com.finances.settlements.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementTest {

  @Test
  void createsImmutableSettlementWithBalancedAllocations() {
    UUID obligationId = UUID.randomUUID();
    Settlement settlement =
        Settlement.create(
            new FinancialEntityId(UUID.randomUUID()),
            ObligationPort.Direction.PAYABLE,
            new Settlement.Terms(
                LocalDate.of(2027, 1, 10),
                UUID.randomUUID(),
                Money.brl("100.00"),
                UUID.randomUUID(),
                "settlement-1"),
            List.of(
                new Settlement.AllocationRequest(
                    obligationId, null, UUID.randomUUID(), Money.brl("100.00"))));

    assertThat(settlement.amount()).isEqualTo(Money.brl("100.00"));
    assertThat(settlement.allocations())
        .singleElement()
        .satisfies(
            item -> {
              assertThat(item.sequence()).isOne();
              assertThat(item.obligationId()).isEqualTo(obligationId);
            });
    assertThatThrownBy(() -> settlement.allocations().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void rejectsUnbalancedAndRepeatedObligationAllocations() {
    UUID obligationId = UUID.randomUUID();
    var allocation =
        new Settlement.AllocationRequest(obligationId, null, UUID.randomUUID(), Money.brl("40.00"));
    assertThatThrownBy(
            () ->
                Settlement.create(
                    new FinancialEntityId(UUID.randomUUID()),
                    ObligationPort.Direction.PAYABLE,
                    new Settlement.Terms(
                        LocalDate.of(2027, 1, 10),
                        UUID.randomUUID(),
                        Money.brl("100.00"),
                        UUID.randomUUID(),
                        "unbalanced"),
                    List.of(allocation)))
        .isInstanceOf(SettlementException.class);

    assertThatThrownBy(
            () ->
                Settlement.create(
                    new FinancialEntityId(UUID.randomUUID()),
                    ObligationPort.Direction.PAYABLE,
                    new Settlement.Terms(
                        LocalDate.of(2027, 1, 10),
                        UUID.randomUUID(),
                        Money.brl("80.00"),
                        UUID.randomUUID(),
                        "duplicate"),
                    List.of(
                        allocation,
                        new Settlement.AllocationRequest(
                            obligationId, null, UUID.randomUUID(), Money.brl("40.00")))))
        .isInstanceOf(SettlementException.class);
  }
}
