package com.finances.reversals.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.api.AccountingPort;
import com.finances.finance.api.OperationLookup;
import com.finances.obligation.api.ObligationPort;
import com.finances.reversals.domain.OperationReversal;
import com.finances.reversals.domain.OperationReversalRepository;
import com.finances.reversals.domain.ReversalException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Reversals {

  public record ReverseOperation(UUID operationId, LocalDate date, String reason, String key) {}

  private final OperationReversalRepository reversals;
  private final OperationLookup operations;
  private final ObligationPort obligations;
  private final AccountingPort accounting;

  public Reversals(
      OperationReversalRepository reversals,
      OperationLookup operations,
      ObligationPort obligations,
      AccountingPort accounting) {
    this.reversals = reversals;
    this.operations = operations;
    this.obligations = obligations;
    this.accounting = accounting;
  }

  public OperationReversal reverse(FinancialEntityId entityId, ReverseOperation command) {
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(command, "command");
    validate(command);
    var existing = reversals.findByIdempotencyKey(entityId, command.key());
    if (existing.isPresent()) {
      return requireSame(existing.get(), command);
    }
    OperationLookup.OperationDetails operation =
        operations
            .findOperationForUpdate(entityId, command.operationId())
            .orElseThrow(() -> new ReversalException("Failed to find operation"));
    var concurrentReplay = reversals.findByIdempotencyKey(entityId, command.key());
    if (concurrentReplay.isPresent()) {
      return requireSame(concurrentReplay.get(), command);
    }
    if (reversals.findByOperationId(entityId, command.operationId()).isPresent()) {
      throw new ReversalException("Failed to reverse an already reversed operation");
    }
    if (operation.reversed()) {
      throw new ReversalException("Failed to reverse an already reversed operation");
    }
    if (obligations.hasUncancelledByOriginOperation(entityId, command.operationId())) {
      throw new ReversalException("Failed to reverse an operation with an uncancelled obligation");
    }
    UUID reversalEntryId =
        accounting.reverseEntry(
            entityId,
            operation.journalEntryId(),
            command.date(),
            "Reversão da operação " + command.operationId() + ": " + command.reason(),
            "REV:" + command.key());
    OperationReversal reversal =
        new OperationReversal(
            UUID.randomUUID(),
            entityId,
            operation.operationId(),
            operation.journalEntryId(),
            reversalEntryId,
            command.date(),
            command.reason(),
            command.key());
    reversals.add(reversal);
    return reversal;
  }

  private static void validate(ReverseOperation command) {
    Objects.requireNonNull(command.operationId(), "operationId");
    Objects.requireNonNull(command.date(), "date");
    if (command.reason() == null || command.reason().isBlank() || command.reason().length() > 255) {
      throw new ReversalException("Failed to validate operation reversal reason");
    }
    if (command.key() == null || command.key().isBlank() || command.key().length() > 96) {
      throw new ReversalException("Failed to validate operation reversal idempotency key");
    }
  }

  private static OperationReversal requireSame(
      OperationReversal existing, ReverseOperation command) {
    if (!existing.operationId().equals(command.operationId())
        || !existing.date().equals(command.date())
        || !existing.reason().equals(command.reason())) {
      throw new ReversalException("Failed to reuse reversal key with a different request");
    }
    return existing;
  }
}
