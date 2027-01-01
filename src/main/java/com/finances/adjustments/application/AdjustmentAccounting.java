package com.finances.adjustments.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryLineRequest;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.api.EntrySide;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentException;
import com.finances.obligation.api.ObligationPort;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class AdjustmentAccounting {

  private final AccountingPort accounting;

  AdjustmentAccounting(AccountingPort accounting) {
    this.accounting = accounting;
  }

  UUID postAdjustment(
      FinancialEntityId entityId,
      ObligationPort.AdjustmentContext context,
      Adjustments.NewAdjustment command) {
    Map<UUID, AccountCategory> categories = accounting.accountCategories(entityId);
    AccountCategory obligationCategory = obligationCategory(context.direction());
    AccountCategory resultCategory = resultCategory(context.direction(), command.delta());
    requireCategory(categories, command.obligationAccountId(), obligationCategory);
    requireCategory(categories, command.resultAccountId(), resultCategory);
    return accounting.postEntry(
        entityId,
        new EntryRequest(
            command.date(),
            "Ajuste "
                + command.type().name().toLowerCase(java.util.Locale.ROOT)
                + ": "
                + command.reason(),
            "ADJ:" + command.idempotencyKey(),
            lines(
                context.direction(),
                command.delta(),
                command.obligationAccountId(),
                command.resultAccountId())));
  }

  UUID postReversal(
      FinancialEntityId entityId,
      ObligationPort.AdjustmentContext context,
      Adjustment adjustment,
      Adjustments.ReverseAdjustment command,
      Money inverseDelta) {
    return accounting.postEntry(
        entityId,
        new EntryRequest(
            command.date(),
            "Estorno do ajuste " + adjustment.id() + ": " + command.reason(),
            "ADR:" + command.idempotencyKey(),
            lines(
                context.direction(),
                inverseDelta,
                adjustment.obligationAccountId(),
                adjustment.resultAccountId())));
  }

  private static List<EntryLineRequest> lines(
      ObligationPort.Direction direction,
      Money delta,
      UUID obligationAccountId,
      UUID resultAccountId) {
    Money amount = absolute(delta);
    boolean increases = delta.isPositive();
    if (direction == ObligationPort.Direction.PAYABLE) {
      return increases
          ? List.of(
              new EntryLineRequest(resultAccountId, EntrySide.DEBIT, amount),
              new EntryLineRequest(obligationAccountId, EntrySide.CREDIT, amount))
          : List.of(
              new EntryLineRequest(obligationAccountId, EntrySide.DEBIT, amount),
              new EntryLineRequest(resultAccountId, EntrySide.CREDIT, amount));
    }
    return increases
        ? List.of(
            new EntryLineRequest(obligationAccountId, EntrySide.DEBIT, amount),
            new EntryLineRequest(resultAccountId, EntrySide.CREDIT, amount))
        : List.of(
            new EntryLineRequest(resultAccountId, EntrySide.DEBIT, amount),
            new EntryLineRequest(obligationAccountId, EntrySide.CREDIT, amount));
  }

  private static AccountCategory obligationCategory(ObligationPort.Direction direction) {
    return direction == ObligationPort.Direction.PAYABLE
        ? AccountCategory.LIABILITY
        : AccountCategory.ASSET;
  }

  private static AccountCategory resultCategory(ObligationPort.Direction direction, Money delta) {
    boolean isExpense =
        direction == ObligationPort.Direction.PAYABLE ? delta.isPositive() : !delta.isPositive();
    return isExpense ? AccountCategory.EXPENSE : AccountCategory.REVENUE;
  }

  private static void requireCategory(
      Map<UUID, AccountCategory> categories, UUID accountId, AccountCategory expected) {
    if (categories.get(accountId) != expected) {
      throw new AdjustmentException("Failed to use an active account with the required category");
    }
  }

  private static Money absolute(Money value) {
    return new Money(value.amount().abs(), value.currency());
  }
}
