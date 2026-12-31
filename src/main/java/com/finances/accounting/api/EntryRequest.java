package com.finances.accounting.api;

import com.finances.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record EntryRequest(
    LocalDate date, String description, String idempotencyKey, List<EntryLineRequest> lines) {

  public EntryRequest(
      LocalDate date,
      String description,
      String idempotencyKey,
      UUID debitAccountId,
      UUID creditAccountId,
      Money amount) {
    this(
        date,
        description,
        idempotencyKey,
        List.of(
            new EntryLineRequest(debitAccountId, EntrySide.DEBIT, amount),
            new EntryLineRequest(creditAccountId, EntrySide.CREDIT, amount)));
  }

  public EntryRequest {
    lines = List.copyOf(lines);
  }
}
