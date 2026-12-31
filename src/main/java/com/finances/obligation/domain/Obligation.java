package com.finances.obligation.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Compromisso financeiro a pagar ou receber, com datas e estado derivado. */
public final class Obligation {

  /** Dados descritivos e de origem da obrigação. */
  public record Metadata(
      UUID id,
      FinancialEntityId entityId,
      ObligationDirection direction,
      String description,
      UUID originOperationId,
      LocalDate accrualDate,
      LocalDate dueDate) {}

  /** Valores acumulados e estado de encerramento/cancelamento. */
  public record Amounts(
      Money originalAmount,
      Money adjustmentAmount,
      Money settledAmount,
      LocalDate lastSettlementDate) {}

  /** Registro de cancelamento da obrigação. */
  public record Cancellation(Instant cancelledAt, String reason) {}

  private final Metadata metadata;
  private final Amounts amounts;
  private final Cancellation cancellation;
  private final String idempotencyKey;

  private Obligation(
      Metadata metadata, Amounts amounts, Cancellation cancellation, String idempotencyKey) {
    this.metadata = validateMetadata(metadata);
    this.amounts = validateAmounts(amounts);
    this.cancellation = cancellation;
    this.idempotencyKey = requireText(idempotencyKey, 100, "Failed to validate idempotency key");
  }

  public static Obligation create(Metadata metadata, Money originalAmount, String idempotencyKey) {
    Objects.requireNonNull(originalAmount, "originalAmount");
    Money zero = Money.zero(originalAmount.currency());
    return new Obligation(
        metadata, new Amounts(originalAmount, zero, zero, null), null, idempotencyKey);
  }

  public static Obligation reconstitute(
      Metadata metadata, Amounts amounts, Cancellation cancellation, String idempotencyKey) {
    return new Obligation(metadata, amounts, cancellation, idempotencyKey);
  }

  public Obligation applyAdjustment(Money delta) {
    Objects.requireNonNull(delta, "delta");
    requireNotCancelled();
    Money nextAdjustment = amounts.adjustmentAmount().add(delta);
    Money nextTotal = amounts.originalAmount().add(nextAdjustment);
    if (nextTotal.compareTo(amounts.settledAmount()) < 0) {
      throw new ObligationException("Failed to adjust obligation below settled amount");
    }
    Amounts nextAmounts =
        new Amounts(
            amounts.originalAmount(),
            nextAdjustment,
            amounts.settledAmount(),
            amounts.lastSettlementDate());
    return new Obligation(metadata, nextAmounts, null, idempotencyKey);
  }

  public Obligation recordSettlement(Money amount, LocalDate settlementDate) {
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(settlementDate, "settlementDate");
    requireNotCancelled();
    if (!amount.isPositive()) {
      throw new ObligationException("Failed to settle obligation with non positive amount");
    }
    if (amount.compareTo(pendingBalance()) > 0) {
      throw new ObligationException("Failed to settle obligation above pending balance");
    }
    Amounts nextAmounts =
        new Amounts(
            amounts.originalAmount(),
            amounts.adjustmentAmount(),
            amounts.settledAmount().add(amount),
            settlementDate);
    return new Obligation(metadata, nextAmounts, null, idempotencyKey);
  }

  public Obligation cancel(Instant cancelledAt, String reason) {
    Objects.requireNonNull(cancelledAt, "cancelledAt");
    requireNotCancelled();
    if (amounts.settledAmount().isPositive()) {
      throw new ObligationException("Failed to cancel obligation with recorded settlements");
    }
    String validReason = requireText(reason, 255, "Failed to validate cancellation reason");
    return new Obligation(
        metadata, amounts, new Cancellation(cancelledAt, validReason), idempotencyKey);
  }

  public Money currentTotal() {
    return amounts.originalAmount().add(amounts.adjustmentAmount());
  }

  public Money pendingBalance() {
    return currentTotal().subtract(amounts.settledAmount());
  }

  public ObligationStatus statusAt(LocalDate referenceDate) {
    if (cancellation != null) {
      return ObligationStatus.CANCELLED;
    }
    if (!pendingBalance().isPositive()) {
      return ObligationStatus.SETTLED;
    }
    if (referenceDate != null && metadata.dueDate().isBefore(referenceDate)) {
      return ObligationStatus.OVERDUE;
    }
    if (amounts.settledAmount().isPositive()) {
      return ObligationStatus.PARTIALLY_SETTLED;
    }
    return ObligationStatus.OPEN;
  }

  public UUID id() {
    return metadata.id();
  }

  public FinancialEntityId entityId() {
    return metadata.entityId();
  }

  public ObligationDirection direction() {
    return metadata.direction();
  }

  public String description() {
    return metadata.description();
  }

  public Optional<UUID> originOperationId() {
    return Optional.ofNullable(metadata.originOperationId());
  }

  public LocalDate accrualDate() {
    return metadata.accrualDate();
  }

  public LocalDate dueDate() {
    return metadata.dueDate();
  }

  public Money originalAmount() {
    return amounts.originalAmount();
  }

  public Money adjustmentAmount() {
    return amounts.adjustmentAmount();
  }

  public Money settledAmount() {
    return amounts.settledAmount();
  }

  public Optional<LocalDate> lastSettlementDate() {
    return Optional.ofNullable(amounts.lastSettlementDate());
  }

  public Optional<Cancellation> cancellation() {
    return Optional.ofNullable(cancellation);
  }

  public String idempotencyKey() {
    return idempotencyKey;
  }

  private void requireNotCancelled() {
    if (cancellation != null) {
      throw new ObligationException("Failed to change a cancelled obligation");
    }
  }

  private static Metadata validateMetadata(Metadata metadata) {
    Objects.requireNonNull(metadata, "metadata");
    Objects.requireNonNull(metadata.id(), "id");
    Objects.requireNonNull(metadata.entityId(), "entityId");
    Objects.requireNonNull(metadata.direction(), "direction");
    Objects.requireNonNull(metadata.accrualDate(), "accrualDate");
    Objects.requireNonNull(metadata.dueDate(), "dueDate");
    requireText(metadata.description(), 255, "Failed to validate obligation description");
    return metadata;
  }

  private static Amounts validateAmounts(Amounts amounts) {
    Objects.requireNonNull(amounts, "amounts");
    Objects.requireNonNull(amounts.originalAmount(), "originalAmount");
    Objects.requireNonNull(amounts.adjustmentAmount(), "adjustmentAmount");
    Objects.requireNonNull(amounts.settledAmount(), "settledAmount");
    if (!amounts.originalAmount().isPositive()) {
      throw new ObligationException("Failed to validate non positive original amount");
    }
    Money total = amounts.originalAmount().add(amounts.adjustmentAmount());
    Money zero = Money.zero(amounts.originalAmount().currency());
    if (!total.isPositive()) {
      throw new ObligationException("Failed to validate non positive obligation total");
    }
    if (amounts.settledAmount().compareTo(zero) < 0
        || amounts.settledAmount().compareTo(total) > 0) {
      throw new ObligationException("Failed to validate settled amount bounds");
    }
    if (amounts.settledAmount().isPositive() != (amounts.lastSettlementDate() != null)) {
      throw new ObligationException("Failed to validate settlement amount and date");
    }
    return amounts;
  }

  private static String requireText(String text, int maxLength, String message) {
    if (text == null || text.isBlank() || text.length() > maxLength) {
      throw new ObligationException(message);
    }
    return text;
  }
}
