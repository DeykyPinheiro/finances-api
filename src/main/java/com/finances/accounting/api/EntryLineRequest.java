package com.finances.accounting.api;

import com.finances.Money;
import java.util.Objects;
import java.util.UUID;

public record EntryLineRequest(UUID accountId, EntrySide side, Money amount) {

  public EntryLineRequest {
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(side, "side");
    Objects.requireNonNull(amount, "amount");
  }
}
