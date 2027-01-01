package com.finances.reversals.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.reversals.domain.OperationReversal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperationReversalJpaEntityTest {

  @Test
  void mapsOperationAndJournalEntryReferences() {
    OperationReversal reversal =
        new OperationReversal(
            UUID.randomUUID(),
            new FinancialEntityId(UUID.randomUUID()),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            LocalDate.of(2027, 1, 10),
            "Lançamento incorreto",
            "operation-reversal-1");

    assertThat(OperationReversalJpaEntity.from(reversal).toDomain()).isEqualTo(reversal);
  }
}
