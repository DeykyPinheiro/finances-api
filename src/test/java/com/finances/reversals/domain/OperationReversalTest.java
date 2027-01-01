package com.finances.reversals.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperationReversalTest {

  @Test
  void requiresDistinctEntriesAndAuditableReasonAndKey() {
    UUID entryId = UUID.randomUUID();
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    LocalDate date = LocalDate.of(2027, 1, 10);
    assertThatThrownBy(
            () ->
                new OperationReversal(
                    UUID.randomUUID(),
                    entityId,
                    UUID.randomUUID(),
                    entryId,
                    entryId,
                    date,
                    "Reversão",
                    "key"))
        .isInstanceOf(ReversalException.class);
    assertThatThrownBy(
            () ->
                new OperationReversal(
                    UUID.randomUUID(),
                    entityId,
                    UUID.randomUUID(),
                    entryId,
                    UUID.randomUUID(),
                    date,
                    " ",
                    "key"))
        .isInstanceOf(ReversalException.class);
    OperationReversal valid =
        new OperationReversal(
            UUID.randomUUID(),
            entityId,
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            date,
            "r".repeat(255),
            "k".repeat(96));
    org.assertj.core.api.Assertions.assertThat(valid.reason()).hasSize(255);
    assertThatThrownBy(
            () ->
                new OperationReversal(
                    UUID.randomUUID(),
                    entityId,
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    date,
                    "r".repeat(256),
                    "key"))
        .isInstanceOf(ReversalException.class);
  }
}
