package com.finances.finance.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryRequest;
import com.finances.finance.api.OperationLookup;
import com.finances.finance.domain.Operation;
import com.finances.finance.domain.OperationRepository;
import com.finances.finance.domain.OperationType;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Operations implements OperationLookup {

  public record NewOperation(
      OperationType type,
      LocalDate date,
      String description,
      Money amount,
      UUID sourceAccountId,
      UUID destinationAccountId,
      String idempotencyKey) {}

  private final AccountingPort accounting;
  private final OperationRepository repository;

  public Operations(AccountingPort accounting, OperationRepository repository) {
    this.accounting = accounting;
    this.repository = repository;
  }

  public Operation register(FinancialEntityId entityId, NewOperation command) {
    requireValidAccounts(entityId, command);
    UUID journalEntryId =
        accounting.postEntry(
            entityId,
            new EntryRequest(
                command.date(),
                command.description(),
                "operation:" + command.idempotencyKey(),
                command.destinationAccountId(),
                command.sourceAccountId(),
                command.amount()));

    var existing = repository.findByJournalEntry(entityId, journalEntryId);
    if (existing.isPresent()) {
      if (existing.get().type() != command.type()) {
        throw new IllegalArgumentException(
            "Failed to reuse idempotency key with a different request");
      }
      return existing.get();
    }
    Operation operation =
        new Operation(
            UUID.randomUUID(),
            entityId,
            command.type(),
            command.date(),
            command.description(),
            command.amount(),
            command.sourceAccountId(),
            command.destinationAccountId(),
            journalEntryId);
    repository.add(operation);
    return operation;
  }

  @Transactional(readOnly = true)
  public Optional<Operation> find(FinancialEntityId entityId, UUID id) {
    return repository.findById(entityId, id);
  }

  @Override
  public boolean exists(FinancialEntityId entityId, UUID operationId) {
    return findOperationForUpdate(entityId, operationId)
        .filter(operation -> !operation.reversed())
        .isPresent();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<OperationLookup.OperationDetails> findOperation(
      FinancialEntityId entityId, UUID operationId) {
    return repository
        .findById(entityId, operationId)
        .map(
            operation ->
                new OperationLookup.OperationDetails(
                    operation.id(),
                    operation.journalEntryId(),
                    accounting.isEntryReversed(entityId, operation.journalEntryId())));
  }

  @Override
  public Optional<OperationLookup.OperationDetails> findOperationForUpdate(
      FinancialEntityId entityId, UUID operationId) {
    return repository
        .findByIdForUpdate(entityId, operationId)
        .map(
            operation ->
                new OperationLookup.OperationDetails(
                    operation.id(),
                    operation.journalEntryId(),
                    accounting.isEntryReversed(entityId, operation.journalEntryId())));
  }

  private void requireValidAccounts(FinancialEntityId entityId, NewOperation command) {
    if (command.sourceAccountId().equals(command.destinationAccountId())) {
      throw new IllegalArgumentException(
          "Failed to use the same account as source and destination");
    }
    Map<UUID, AccountCategory> types = accounting.accountCategories(entityId);
    AccountCategory source = types.get(command.sourceAccountId());
    AccountCategory destination = types.get(command.destinationAccountId());
    if (source == null || destination == null || !command.type().accepts(source, destination)) {
      throw new IllegalArgumentException("Failed to validate operation accounts");
    }
  }
}
