package com.finances.treasury.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountingPort;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationItem;
import com.finances.treasury.domain.ReconciliationRepository;
import com.finances.treasury.domain.ReconciliationStatus;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import com.finances.treasury.domain.TreasuryException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Reconciliations {

  public record StatementLine(
      String reference, LocalDate date, Money amount, UUID journalEntryId) {}

  public record NewReconciliation(
      UUID treasuryAccountId,
      LocalDate from,
      LocalDate to,
      Money externalClosingBalance,
      String reason,
      String idempotencyKey,
      List<StatementLine> statementLines) {
    public NewReconciliation {
      statementLines = statementLines == null ? null : List.copyOf(statementLines);
    }
  }

  private final TreasuryAccountRepository accounts;
  private final ReconciliationRepository reconciliations;
  private final AccountingPort accounting;

  public Reconciliations(
      TreasuryAccountRepository accounts,
      ReconciliationRepository reconciliations,
      AccountingPort accounting) {
    this.accounts = accounts;
    this.reconciliations = reconciliations;
    this.accounting = accounting;
  }

  public Reconciliation reconcile(FinancialEntityId entityId, NewReconciliation command) {
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(command, "command");
    validate(command);
    accounts.lockActive(entityId);
    var existing = reconciliations.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (existing.isPresent()) {
      if (!sameRequest(existing.get(), command)) {
        throw new TreasuryException("Failed to reuse reconciliation key with a different request");
      }
      return existing.get();
    }
    TreasuryAccount account = requireLiquidAccount(entityId, command.treasuryAccountId());
    command.statementLines().stream()
        .map(StatementLine::amount)
        .filter(amount -> !amount.currency().equals(command.externalClosingBalance().currency()))
        .findAny()
        .ifPresent(
            ignored -> {
              throw new TreasuryException("Failed to reconcile different currencies");
            });
    List<AccountingPort.AccountMovement> movements =
        accounting.accountMovements(entityId, account.accountId(), command.from(), command.to());
    List<ReconciliationItem> items = compare(command.statementLines(), movements);
    Money ledgerBalance = accounting.balance(entityId, account.accountId(), command.to());
    if (!ledgerBalance.currency().equals(command.externalClosingBalance().currency())) {
      throw new TreasuryException("Failed to reconcile different currencies");
    }
    Reconciliation reconciliation =
        new Reconciliation(
            UUID.randomUUID(),
            entityId,
            account.id(),
            command.from(),
            command.to(),
            command.externalClosingBalance(),
            ledgerBalance,
            command.externalClosingBalance().subtract(ledgerBalance),
            command.reason(),
            command.idempotencyKey(),
            items);
    return reconciliations.add(reconciliation);
  }

  @Transactional(readOnly = true)
  public List<Reconciliation> history(FinancialEntityId entityId, UUID treasuryAccountId) {
    return reconciliations.findByAccount(entityId, treasuryAccountId);
  }

  private TreasuryAccount requireLiquidAccount(FinancialEntityId entityId, UUID id) {
    return accounts.findActive(entityId).stream()
        .filter(account -> account.id().equals(id))
        .filter(account -> account.kind() != TreasuryAccountKind.CREDIT_CARD)
        .findFirst()
        .orElseThrow(() -> new TreasuryException("Failed to find a liquid treasury account"));
  }

  private static List<ReconciliationItem> compare(
      List<StatementLine> statement, List<AccountingPort.AccountMovement> movements) {
    List<ReconciliationItem> result = new ArrayList<>();
    Set<String> references = new HashSet<>();
    Set<UUID> matchedEntries = new HashSet<>();
    for (int i = 0; i < statement.size(); i++) {
      StatementLine line = statement.get(i);
      AccountingPort.AccountMovement movement = find(movements, line.journalEntryId());
      ReconciliationStatus status = status(line, movement, references, matchedEntries);
      result.add(
          new ReconciliationItem(
              i + 1,
              line.reference(),
              line.date(),
              line.amount(),
              line.journalEntryId(),
              movement == null ? null : signed(movement),
              status));
    }
    for (AccountingPort.AccountMovement movement : movements) {
      if (!matchedEntries.contains(movement.journalEntryId())) {
        result.add(
            new ReconciliationItem(
                result.size() + 1,
                "LEDGER:" + movement.journalEntryId(),
                movement.date(),
                signed(movement),
                movement.journalEntryId(),
                signed(movement),
                ReconciliationStatus.MISSING_IN_STATEMENT));
      }
    }
    return List.copyOf(result);
  }

  private static ReconciliationStatus status(
      StatementLine line,
      AccountingPort.AccountMovement movement,
      Set<String> references,
      Set<UUID> matchedEntries) {
    if (!references.add(line.reference())) {
      return ReconciliationStatus.DUPLICATE_STATEMENT_LINE;
    }
    if (line.journalEntryId() == null) {
      return ReconciliationStatus.MISSING_IN_LEDGER;
    }
    if (!matchedEntries.add(line.journalEntryId())) {
      return ReconciliationStatus.DUPLICATE_STATEMENT_LINE;
    }
    if (movement == null) {
      return ReconciliationStatus.UNKNOWN_LEDGER_ENTRY;
    }
    Money ledgerAmount = signed(movement);
    return line.date().equals(movement.date()) && line.amount().equals(ledgerAmount)
        ? ReconciliationStatus.MATCHED
        : ReconciliationStatus.DIVERGENT_AMOUNT_OR_DATE;
  }

  private static AccountingPort.AccountMovement find(
      List<AccountingPort.AccountMovement> movements, UUID journalEntryId) {
    if (journalEntryId == null) {
      return null;
    }
    return movements.stream()
        .filter(movement -> movement.journalEntryId().equals(journalEntryId))
        .findFirst()
        .orElse(null);
  }

  private static Money signed(AccountingPort.AccountMovement movement) {
    return movement.increasesBalance()
        ? movement.amount()
        : new Money(movement.amount().amount().negate(), movement.amount().currency());
  }

  private static void validate(NewReconciliation command) {
    Objects.requireNonNull(command.treasuryAccountId(), "treasuryAccountId");
    Objects.requireNonNull(command.from(), "from");
    Objects.requireNonNull(command.to(), "to");
    Objects.requireNonNull(command.externalClosingBalance(), "externalClosingBalance");
    if (command.from().isAfter(command.to())) {
      throw new TreasuryException("Failed to validate reconciliation period");
    }
    if (command.statementLines() == null) {
      throw new TreasuryException("Failed to validate statement lines");
    }
    if (command.reason() == null || command.reason().isBlank() || command.reason().length() > 255) {
      throw new TreasuryException("Failed to validate reconciliation reason");
    }
    if (command.idempotencyKey() == null
        || command.idempotencyKey().isBlank()
        || command.idempotencyKey().length() > 100) {
      throw new TreasuryException("Failed to validate reconciliation idempotency key");
    }
    for (StatementLine line : command.statementLines()) {
      Objects.requireNonNull(line, "statementLine");
      Objects.requireNonNull(line.date(), "statementDate");
      Objects.requireNonNull(line.amount(), "statementAmount");
      if (line.date().isBefore(command.from()) || line.date().isAfter(command.to())) {
        throw new TreasuryException("Failed to validate statement line date");
      }
      if (!line.amount().isPositive() && line.amount().amount().signum() == 0) {
        throw new TreasuryException("Failed to validate zero statement line");
      }
    }
  }

  private static boolean sameRequest(Reconciliation existing, NewReconciliation command) {
    if (!existing.treasuryAccountId().equals(command.treasuryAccountId())
        || !existing.from().equals(command.from())
        || !existing.to().equals(command.to())
        || !existing.externalClosingBalance().equals(command.externalClosingBalance())
        || !existing.reason().equals(command.reason())
        || existing.items().stream()
                .filter(item -> item.status() != ReconciliationStatus.MISSING_IN_STATEMENT)
                .count()
            != command.statementLines().size()) {
      return false;
    }
    for (int i = 0; i < command.statementLines().size(); i++) {
      StatementLine line = command.statementLines().get(i);
      ReconciliationItem item = existing.items().get(i);
      if (!item.statementReference().equals(line.reference())
          || !item.statementDate().equals(line.date())
          || !item.statementAmount().equals(line.amount())
          || !Objects.equals(item.journalEntryId(), line.journalEntryId())) {
        return false;
      }
    }
    return true;
  }
}
