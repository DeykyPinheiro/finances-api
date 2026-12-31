package com.finances.installments.domain;

import com.finances.Money;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Valida o rateio dos valores contratados entre as contas de pagamento. */
final class InstallmentAccountSplits {

  private InstallmentAccountSplits() {}

  static void validate(InstallmentPlan.Terms terms) {
    if (terms.accountSplits().isEmpty()) {
      return;
    }
    Set<UUID> accountIds = new HashSet<>();
    Money principal = Money.zero(terms.principalAmount().currency());
    Money interest = Money.zero(terms.interestAmount().currency());
    Money downPayment = Money.zero(terms.downPaymentAmount().currency());
    for (InstallmentPlan.AccountSplit split : terms.accountSplits()) {
      validateSplit(split, accountIds, terms);
      principal = principal.add(split.principalAmount());
      interest = interest.add(split.interestAmount());
      downPayment = downPayment.add(split.downPaymentAmount());
    }
    if (!principal.equals(terms.principalAmount())
        || !interest.equals(terms.interestAmount())
        || !downPayment.equals(terms.downPaymentAmount())) {
      throw new InstallmentException("Failed to validate account split totals");
    }
  }

  private static void validateSplit(
      InstallmentPlan.AccountSplit split, Set<UUID> accountIds, InstallmentPlan.Terms terms) {
    if (split == null) {
      throw new InstallmentException("Failed to validate account split");
    }
    if (split.accountId() == null
        || split.principalAmount() == null
        || split.interestAmount() == null
        || split.downPaymentAmount() == null) {
      throw new InstallmentException("Failed to validate account split values");
    }
    Money zero = Money.zero(terms.principalAmount().currency());
    if (!accountIds.add(split.accountId())
        || split.principalAmount().compareTo(zero) < 0
        || split.interestAmount().compareTo(zero) < 0
        || split.downPaymentAmount().compareTo(zero) < 0
        || split.downPaymentAmount().compareTo(split.principalAmount()) > 0
        || (!split.principalAmount().isPositive() && !split.interestAmount().isPositive())) {
      throw new InstallmentException("Failed to validate account split");
    }
  }
}
