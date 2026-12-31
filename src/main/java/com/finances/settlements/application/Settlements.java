package com.finances.settlements.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryLineRequest;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.api.EntrySide;
import com.finances.installments.api.InstallmentPort;
import com.finances.obligation.api.ObligationPort;
import com.finances.settlements.domain.Settlement;
import com.finances.settlements.domain.SettlementException;
import com.finances.settlements.domain.SettlementRepository;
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
public class Settlements {

  public record NewSettlement(
      LocalDate date,
      UUID cashAccountId,
      Money amount,
      List<Settlement.AllocationRequest> allocations,
      String idempotencyKey) {
    public NewSettlement {
      allocations = allocations == null ? null : List.copyOf(allocations);
    }
  }

  private final SettlementRepository repository;
  private final ObligationPort obligations;
  private final InstallmentPort installments;
  private final AccountingPort accounting;

  public Settlements(
      SettlementRepository repository,
      ObligationPort obligations,
      InstallmentPort installments,
      AccountingPort accounting) {
    this.repository = repository;
    this.obligations = obligations;
    this.installments = installments;
    this.accounting = accounting;
  }

  public Settlement create(FinancialEntityId entityId, NewSettlement command) {
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(command, "command");
    validateCommand(command);
    Settlement existing =
        repository.findByIdempotencyKey(entityId, command.idempotencyKey()).orElse(null);
    if (existing != null) {
      return requireSameRequest(existing, command);
    }
    var accountCategories = accounting.accountCategories(entityId);
    requireAccountCategory(accountCategories, command.cashAccountId(), AccountCategory.ASSET);
    ObligationPort.Direction direction = direction(entityId, command.allocations());
    List<EntryLineRequest> lines = ledgerLines(command, direction, accountCategories);
    UUID journalEntryId =
        accounting.postEntry(
            entityId,
            new EntryRequest(
                command.date(),
                "Liquidação " + command.idempotencyKey(),
                "S:" + command.idempotencyKey(),
                lines));

    for (Settlement.AllocationRequest allocation : command.allocations()) {
      obligations.recordSettlement(
          entityId, allocation.obligationId(), allocation.amount(), command.date());
    }
    Settlement settlement =
        Settlement.create(
            entityId,
            direction,
            new Settlement.Terms(
                command.date(),
                command.cashAccountId(),
                command.amount(),
                journalEntryId,
                command.idempotencyKey()),
            command.allocations());
    repository.add(settlement);
    return settlement;
  }

  private ObligationPort.Direction direction(
      FinancialEntityId entityId, List<Settlement.AllocationRequest> allocations) {
    ObligationPort.Direction result = null;
    List<Settlement.AllocationRequest> lockOrder =
        allocations.stream()
            .sorted(java.util.Comparator.comparing(item -> item.obligationId().toString()))
            .toList();
    for (Settlement.AllocationRequest allocation : lockOrder) {
      ObligationPort.SettlementContext context =
          obligations.settlementContext(entityId, allocation.obligationId());
      if (result != null && result != context.direction()) {
        throw new SettlementException("Failed to mix payable and receivable obligations");
      }
      if (!context.totalAmount().currency().equals(allocation.amount().currency())) {
        throw new SettlementException("Failed to settle obligation with a different currency");
      }
      if (allocation.amount().compareTo(context.pendingBalance()) > 0) {
        throw new SettlementException("Failed to allocate above obligation pending balance");
      }
      validateInstallment(entityId, allocation);
      result = context.direction();
    }
    if (result == null) {
      throw new SettlementException("Failed to create settlement without obligations");
    }
    return result;
  }

  private List<EntryLineRequest> ledgerLines(
      NewSettlement command,
      ObligationPort.Direction direction,
      java.util.Map<UUID, AccountCategory> accountCategories) {
    List<EntryLineRequest> lines = new ArrayList<>();
    if (direction == ObligationPort.Direction.RECEIVABLE) {
      lines.add(new EntryLineRequest(command.cashAccountId(), EntrySide.DEBIT, command.amount()));
    }
    AccountCategory obligationCategory = obligationCategory(direction);
    EntrySide obligationSide = obligationSide(direction);
    for (Settlement.AllocationRequest allocation : command.allocations()) {
      requireAccountCategory(
          accountCategories, allocation.obligationAccountId(), obligationCategory);
      lines.add(
          new EntryLineRequest(
              allocation.obligationAccountId(), obligationSide, allocation.amount()));
    }
    if (direction == ObligationPort.Direction.PAYABLE) {
      lines.add(new EntryLineRequest(command.cashAccountId(), EntrySide.CREDIT, command.amount()));
    }
    return List.copyOf(lines);
  }

  private void validateInstallment(
      FinancialEntityId entityId, Settlement.AllocationRequest allocation) {
    var installmentForObligation =
        installments.findByObligationId(entityId, allocation.obligationId());
    if (allocation.installmentId() == null) {
      if (installmentForObligation.isPresent()) {
        throw new SettlementException(
            "Failed to allocate an installment without its installment id");
      }
      return;
    }
    InstallmentPort.InstallmentDetails installment =
        installments
            .findById(entityId, allocation.installmentId())
            .orElseThrow(() -> new SettlementException("Failed to find installment"));
    if (!installment.obligationId().equals(allocation.obligationId())) {
      throw new SettlementException("Failed to match installment and obligation");
    }
  }

  private static AccountCategory obligationCategory(ObligationPort.Direction direction) {
    return direction == ObligationPort.Direction.PAYABLE
        ? AccountCategory.LIABILITY
        : AccountCategory.ASSET;
  }

  private static EntrySide obligationSide(ObligationPort.Direction direction) {
    return direction == ObligationPort.Direction.PAYABLE ? EntrySide.DEBIT : EntrySide.CREDIT;
  }

  private void requireAccountCategory(
      java.util.Map<UUID, AccountCategory> categories, UUID accountId, AccountCategory expected) {
    if (categories.get(accountId) != expected) {
      throw new SettlementException("Failed to use an active account with the required category");
    }
  }

  private void validateCommand(NewSettlement command) {
    Objects.requireNonNull(command.date(), "date");
    Objects.requireNonNull(command.cashAccountId(), "cashAccountId");
    Objects.requireNonNull(command.amount(), "amount");
    if (command.allocations() == null || command.allocations().isEmpty()) {
      throw new SettlementException("Failed to create settlement without allocations");
    }
    if (command.idempotencyKey() == null
        || command.idempotencyKey().isBlank()
        || command.idempotencyKey().length() > 100) {
      throw new SettlementException("Failed to validate settlement idempotency key");
    }
    if (!command.amount().isPositive()) {
      throw new SettlementException("Failed to validate settlement amount");
    }
    Set<UUID> obligationIds = new HashSet<>();
    Money allocated = Money.zero(command.amount().currency());
    for (Settlement.AllocationRequest allocation : command.allocations()) {
      if (!obligationIds.add(allocation.obligationId())) {
        throw new SettlementException("Failed to allocate one obligation more than once");
      }
      if (!allocation.amount().currency().equals(command.amount().currency())) {
        throw new SettlementException("Failed to allocate different currencies in one settlement");
      }
      allocated = allocated.add(allocation.amount());
    }
    if (!allocated.equals(command.amount())) {
      throw new SettlementException("Failed to balance settlement allocations");
    }
  }

  private static Settlement requireSameRequest(Settlement existing, NewSettlement command) {
    if (!existing.matchesRequest(
        command.date(), command.cashAccountId(), command.amount(), command.allocations())) {
      throw new SettlementException("Failed to reuse settlement key with a different request");
    }
    return existing;
  }
}
