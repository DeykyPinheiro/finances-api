package com.finances.settlements.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.api.ObligationPort;
import com.finances.settlements.domain.Settlement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementJpaEntitiesTest {

  @Test
  void mapsSettlementAndAllocationsRoundTrip() {
    UUID entityId = UUID.randomUUID();
    UUID obligationId = UUID.randomUUID();
    UUID cashAccountId = UUID.randomUUID();
    UUID obligationAccountId = UUID.randomUUID();
    UUID journalEntryId = UUID.randomUUID();
    Settlement settlement =
        Settlement.create(
            new FinancialEntityId(entityId),
            ObligationPort.Direction.PAYABLE,
            new Settlement.Terms(
                LocalDate.of(2027, 1, 10),
                cashAccountId,
                Money.brl("50.00"),
                journalEntryId,
                "settlement-map"),
            List.of(
                new Settlement.AllocationRequest(
                    obligationId, null, obligationAccountId, Money.brl("50.00"))));
    SettlementJpaEntity entity = SettlementJpaEntity.from(settlement);
    SettlementAllocationJpaEntity allocationEntity =
        SettlementAllocationJpaEntity.from(
            entityId, settlement.id(), settlement.allocations().get(0));

    Settlement restored = entity.toDomain(List.of(allocationEntity.toDomain()));

    assertThat(restored.id()).isEqualTo(settlement.id());
    assertThat(restored.entityId()).isEqualTo(settlement.entityId());
    assertThat(restored.direction()).isEqualTo(settlement.direction());
    assertThat(restored.journalEntryId()).isEqualTo(journalEntryId);
    assertThat(restored.allocations()).containsExactlyElementsOf(settlement.allocations());
  }
}
