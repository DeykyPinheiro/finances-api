package com.finances.adjustments.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentException;
import com.finances.adjustments.domain.AdjustmentRepository;
import com.finances.adjustments.domain.AdjustmentReversal;
import com.finances.adjustments.domain.AdjustmentReversalRepository;
import com.finances.adjustments.domain.AdjustmentType;
import com.finances.obligation.api.ObligationPort;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Adjustments {

  public record NewAdjustment(
      UUID obligationId,
      AdjustmentType type,
      Money delta,
      LocalDate date,
      String reason,
      UUID obligationAccountId,
      UUID resultAccountId,
      String idempotencyKey) {}

  public record ReverseAdjustment(
      UUID adjustmentId, Money amount, LocalDate date, String reason, String idempotencyKey) {}

  private final AdjustmentRepository adjustments;
  private final AdjustmentReversalRepository reversals;
  private final ObligationPort obligations;
  private final AdjustmentAccounting adjustmentAccounting;

  public Adjustments(
      AdjustmentRepository adjustments,
      AdjustmentReversalRepository reversals,
      ObligationPort obligations,
      AdjustmentAccounting adjustmentAccounting) {
    this.adjustments = adjustments;
    this.reversals = reversals;
    this.obligations = obligations;
    this.adjustmentAccounting = adjustmentAccounting;
  }

  public Adjustment apply(FinancialEntityId entityId, NewAdjustment command) {
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(command, "command");
    validateCommand(command);
    var existing = adjustments.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (existing.isPresent()) {
      return requireSame(existing.get(), command);
    }
    ObligationPort.AdjustmentContext context =
        obligations.adjustmentContext(entityId, command.obligationId());
    requireApplicable(context, command.delta());
    UUID journalEntryId = adjustmentAccounting.postAdjustment(entityId, context, command);
    var concurrentReplay = adjustments.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (concurrentReplay.isPresent()) {
      return requireSame(concurrentReplay.get(), command);
    }
    obligations.recordAdjustment(entityId, command.obligationId(), command.delta());
    Adjustment adjustment =
        new Adjustment(
            UUID.randomUUID(),
            entityId,
            command.obligationId(),
            command.type(),
            command.delta(),
            command.date(),
            command.reason(),
            command.obligationAccountId(),
            command.resultAccountId(),
            journalEntryId,
            command.idempotencyKey());
    adjustments.add(adjustment);
    return adjustment;
  }

  public AdjustmentReversal reverse(FinancialEntityId entityId, ReverseAdjustment command) {
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(command, "command");
    validateReverseCommand(command);
    var existing = reversals.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (existing.isPresent()) {
      return requireSame(existing.get(), command);
    }
    Adjustment adjustment =
        adjustments
            .findByIdForUpdate(entityId, command.adjustmentId())
            .orElseThrow(() -> new AdjustmentException("Failed to find adjustment"));
    var concurrentReplay = reversals.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (concurrentReplay.isPresent()) {
      return requireSame(concurrentReplay.get(), command);
    }
    Money reversed =
        adjustments.totalReversed(
            entityId, adjustment.id(), Money.zero(adjustment.delta().currency()));
    Money remaining = absolute(adjustment.delta()).subtract(reversed);
    if (!command.amount().currency().equals(adjustment.delta().currency())
        || command.amount().compareTo(remaining) > 0) {
      throw new AdjustmentException("Failed to reverse above the adjustment remaining amount");
    }
    Money inverseDelta =
        new Money(
            command
                .amount()
                .amount()
                .multiply(BigDecimal.valueOf(-adjustment.delta().amount().signum())),
            command.amount().currency());
    ObligationPort.AdjustmentContext context =
        obligations.adjustmentContext(entityId, adjustment.obligationId());
    requireApplicable(context, inverseDelta);
    UUID journalEntryId =
        adjustmentAccounting.postReversal(entityId, context, adjustment, command, inverseDelta);
    obligations.recordAdjustment(entityId, adjustment.obligationId(), inverseDelta);
    AdjustmentReversal reversal =
        new AdjustmentReversal(
            UUID.randomUUID(),
            entityId,
            adjustment.id(),
            command.amount(),
            command.date(),
            command.reason(),
            journalEntryId,
            command.idempotencyKey());
    reversals.add(reversal);
    return reversal;
  }

  private static void requireApplicable(ObligationPort.AdjustmentContext context, Money delta) {
    if (!context.totalAmount().currency().equals(delta.currency())) {
      throw new AdjustmentException("Failed to adjust obligation with a different currency");
    }
    if (context.totalAmount().add(delta).compareTo(context.settledAmount()) < 0) {
      throw new AdjustmentException("Failed to adjust obligation below settled amount");
    }
  }

  private static Money absolute(Money value) {
    return new Money(value.amount().abs(), value.currency());
  }

  private static void validateCommand(NewAdjustment command) {
    Objects.requireNonNull(command.obligationId(), "obligationId");
    Objects.requireNonNull(command.type(), "type");
    Objects.requireNonNull(command.delta(), "delta");
    Objects.requireNonNull(command.date(), "date");
    Objects.requireNonNull(command.obligationAccountId(), "obligationAccountId");
    Objects.requireNonNull(command.resultAccountId(), "resultAccountId");
    if (command.reason() == null || command.reason().isBlank() || command.reason().length() > 255) {
      throw new AdjustmentException("Failed to validate adjustment reason");
    }
    if (command.idempotencyKey() == null
        || command.idempotencyKey().isBlank()
        || command.idempotencyKey().length() > 96) {
      throw new AdjustmentException("Failed to validate adjustment idempotency key");
    }
  }

  private static void validateReverseCommand(ReverseAdjustment command) {
    Objects.requireNonNull(command.adjustmentId(), "adjustmentId");
    Objects.requireNonNull(command.amount(), "amount");
    Objects.requireNonNull(command.date(), "date");
    if (!command.amount().isPositive()) {
      throw new AdjustmentException("Failed to validate reversal amount");
    }
    if (command.reason() == null || command.reason().isBlank() || command.reason().length() > 255) {
      throw new AdjustmentException("Failed to validate adjustment reversal reason");
    }
    if (command.idempotencyKey() == null
        || command.idempotencyKey().isBlank()
        || command.idempotencyKey().length() > 96) {
      throw new AdjustmentException("Failed to validate adjustment reversal idempotency key");
    }
  }

  private static Adjustment requireSame(Adjustment existing, NewAdjustment command) {
    boolean same =
        existing.obligationId().equals(command.obligationId())
            && existing.type() == command.type()
            && existing.delta().equals(command.delta())
            && existing.date().equals(command.date())
            && existing.reason().equals(command.reason())
            && existing.obligationAccountId().equals(command.obligationAccountId())
            && existing.resultAccountId().equals(command.resultAccountId());
    if (!same) {
      throw new AdjustmentException("Failed to reuse adjustment key with a different request");
    }
    return existing;
  }

  private static AdjustmentReversal requireSame(
      AdjustmentReversal existing, ReverseAdjustment command) {
    boolean same =
        existing.adjustmentId().equals(command.adjustmentId())
            && existing.amount().equals(command.amount())
            && existing.date().equals(command.date())
            && existing.reason().equals(command.reason());
    if (!same) {
      throw new AdjustmentException(
          "Failed to reuse adjustment reversal key with a different request");
    }
    return existing;
  }
}
