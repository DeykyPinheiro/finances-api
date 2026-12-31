package com.finances.settlements.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Pagamento ou recebimento confirmado, imutável e conciliável com o livro-razão. */
public final class Settlement {

  private final UUID id;
  private final FinancialEntityId entityId;
  private final ObligationPort.Direction direction;
  private final LocalDate date;
  private final UUID cashAccountId;
  private final Money amount;
  private final UUID journalEntryId;
  private final String idempotencyKey;
  private final List<SettlementAllocation> allocations;

  private Settlement(
      UUID id,
      FinancialEntityId entityId,
      ObligationPort.Direction direction,
      Terms terms,
      List<SettlementAllocation> allocations) {
    this.id = Objects.requireNonNull(id, "id");
    this.entityId = Objects.requireNonNull(entityId, "entityId");
    this.direction = Objects.requireNonNull(direction, "direction");
    this.date = Objects.requireNonNull(terms.date(), "date");
    this.cashAccountId = Objects.requireNonNull(terms.cashAccountId(), "cashAccountId");
    this.amount = Objects.requireNonNull(terms.amount(), "amount");
    this.journalEntryId = Objects.requireNonNull(terms.journalEntryId(), "journalEntryId");
    this.idempotencyKey = requireText(terms.idempotencyKey());
    this.allocations = List.copyOf(allocations);
    validateAllocations();
  }

  public static Settlement create(
      FinancialEntityId entityId,
      ObligationPort.Direction direction,
      Terms terms,
      List<AllocationRequest> requestedAllocations) {
    Objects.requireNonNull(requestedAllocations, "allocations");
    List<SettlementAllocation> allocations =
        java.util.stream.IntStream.range(0, requestedAllocations.size())
            .mapToObj(
                index -> {
                  AllocationRequest request = requestedAllocations.get(index);
                  return new SettlementAllocation(
                      UUID.randomUUID(),
                      index + 1,
                      request.obligationId(),
                      request.installmentId(),
                      request.obligationAccountId(),
                      request.amount());
                })
            .toList();
    return new Settlement(UUID.randomUUID(), entityId, direction, terms, allocations);
  }

  public static Settlement reconstitute(
      UUID id,
      FinancialEntityId entityId,
      ObligationPort.Direction direction,
      Terms terms,
      List<SettlementAllocation> allocations) {
    return new Settlement(id, entityId, direction, terms, allocations);
  }

  public record Terms(
      LocalDate date,
      UUID cashAccountId,
      Money amount,
      UUID journalEntryId,
      String idempotencyKey) {}

  public boolean matchesRequest(
      LocalDate requestDate,
      UUID requestCashAccountId,
      Money requestAmount,
      List<AllocationRequest> requests) {
    if (!date.equals(requestDate)
        || !cashAccountId.equals(requestCashAccountId)
        || !amount.equals(requestAmount)
        || allocations.size() != requests.size()) {
      return false;
    }
    for (int index = 0; index < allocations.size(); index++) {
      if (!allocations.get(index).matches(requests.get(index))) {
        return false;
      }
    }
    return true;
  }

  private void validateAllocations() {
    if (!amount.isPositive() || allocations.isEmpty()) {
      throw new SettlementException("Failed to validate settlement amount and allocations");
    }
    Set<UUID> obligationIds = new HashSet<>();
    Money allocated = Money.zero(amount.currency());
    for (SettlementAllocation allocation : allocations) {
      if (!obligationIds.add(allocation.obligationId())) {
        throw new SettlementException("Failed to allocate one obligation more than once");
      }
      if (!allocation.amount().currency().equals(amount.currency())) {
        throw new SettlementException("Failed to allocate different currencies in one settlement");
      }
      allocated = allocated.add(allocation.amount());
    }
    if (!allocated.equals(amount)) {
      throw new SettlementException("Failed to balance settlement allocations");
    }
  }

  private static String requireText(String value) {
    if (value == null || value.isBlank() || value.length() > 100) {
      throw new SettlementException("Failed to validate settlement idempotency key");
    }
    return value;
  }

  public record AllocationRequest(
      UUID obligationId, UUID installmentId, UUID obligationAccountId, Money amount) {

    public AllocationRequest {
      Objects.requireNonNull(obligationId, "obligationId");
      Objects.requireNonNull(obligationAccountId, "obligationAccountId");
      Objects.requireNonNull(amount, "amount");
      if (!amount.isPositive()) {
        throw new SettlementException("Failed to validate settlement allocation amount");
      }
    }
  }

  public UUID id() {
    return id;
  }

  public FinancialEntityId entityId() {
    return entityId;
  }

  public ObligationPort.Direction direction() {
    return direction;
  }

  public LocalDate date() {
    return date;
  }

  public UUID cashAccountId() {
    return cashAccountId;
  }

  public Money amount() {
    return amount;
  }

  public UUID journalEntryId() {
    return journalEntryId;
  }

  public String idempotencyKey() {
    return idempotencyKey;
  }

  public List<SettlementAllocation> allocations() {
    return allocations;
  }
}
