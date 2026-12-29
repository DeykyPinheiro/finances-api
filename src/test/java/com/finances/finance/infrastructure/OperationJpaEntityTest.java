package com.finances.finance.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.finance.domain.Operation;
import com.finances.finance.domain.OperationType;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperationJpaEntityTest {

  @Test
  void mapsOperationEntityRoundTrip() {
    Operation operation =
        new Operation(
            UUID.randomUUID(),
            new FinancialEntityId(UUID.randomUUID()),
            OperationType.TRANSFER,
            LocalDate.of(2026, 12, 29),
            "Transferência",
            Money.brl("20.00"),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID());

    Operation restored = OperationJpaEntity.from(operation).toDomain();
    assertThat(restored).isEqualTo(operation);
  }
}
