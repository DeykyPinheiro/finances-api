package com.finances.accounting.domain;

import com.finances.FinancialEntityId;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/** Período mensal de escrituração contábil. Ausência de registro equivale a período aberto. */
public record AccountingPeriod(
    UUID id,
    FinancialEntityId entityId,
    YearMonth period,
    Status status,
    Instant changedAt,
    String reason) {

  public enum Status {
    OPEN,
    CLOSED
  }

  public AccountingPeriod {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(period, "period");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(changedAt, "changedAt");
    if (reason == null || reason.isBlank() || reason.length() > 255) {
      throw new AccountingException("Failed to validate accounting period reason");
    }
  }

  public static AccountingPeriod closed(
      FinancialEntityId entityId, YearMonth period, Instant closedAt, String reason) {
    return new AccountingPeriod(
        UUID.randomUUID(), entityId, period, Status.CLOSED, closedAt, reason);
  }

  public AccountingPeriod close(Instant closedAt, String reason) {
    if (status == Status.CLOSED) {
      throw new AccountingException("Failed to close an already closed accounting period");
    }
    return new AccountingPeriod(id, entityId, period, Status.CLOSED, closedAt, reason);
  }

  public AccountingPeriod reopen(Instant reopenedAt, String reason) {
    if (status == Status.OPEN) {
      throw new AccountingException("Failed to reopen an already open accounting period");
    }
    return new AccountingPeriod(id, entityId, period, Status.OPEN, reopenedAt, reason);
  }

  public boolean isClosed() {
    return status == Status.CLOSED;
  }
}
