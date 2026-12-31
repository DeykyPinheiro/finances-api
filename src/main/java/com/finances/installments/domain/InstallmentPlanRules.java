package com.finances.installments.domain;

import com.finances.Money;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Invariantes do agregado de parcelamento, separadas da sua API de operações. */
final class InstallmentPlanRules {

  private InstallmentPlanRules() {}

  static InstallmentPlan.Metadata validateMetadata(InstallmentPlan.Metadata metadata) {
    Objects.requireNonNull(metadata, "metadata");
    Objects.requireNonNull(metadata.id(), "id");
    Objects.requireNonNull(metadata.entityId(), "entityId");
    Objects.requireNonNull(metadata.direction(), "direction");
    Objects.requireNonNull(metadata.accrualDate(), "accrualDate");
    requireText(metadata.description(), 255, "Failed to validate plan description");
    requireText(metadata.idempotencyKey(), 100, "Failed to validate plan idempotency key");
    if ((metadata.supersedesPlanId() == null) != (metadata.renegotiationReason() == null)) {
      throw new InstallmentException("Failed to validate plan renegotiation reference");
    }
    if (metadata.renegotiationReason() != null) {
      requireText(metadata.renegotiationReason(), 255, "Failed to validate renegotiation reason");
    }
    return metadata;
  }

  static InstallmentPlan.Terms validateTerms(InstallmentPlan.Terms terms) {
    Objects.requireNonNull(terms, "terms");
    Objects.requireNonNull(terms.principalAmount(), "principalAmount");
    Objects.requireNonNull(terms.interestAmount(), "interestAmount");
    Objects.requireNonNull(terms.downPaymentAmount(), "downPaymentAmount");
    Objects.requireNonNull(terms.interestTreatment(), "interestTreatment");
    Objects.requireNonNull(terms.accountSplits(), "accountSplits");
    Money zero = Money.zero(terms.principalAmount().currency());
    Money regularTotal =
        terms.principalAmount().subtract(terms.downPaymentAmount()).add(terms.interestAmount());
    if (!terms.principalAmount().isPositive()
        || terms.interestAmount().compareTo(zero) < 0
        || terms.downPaymentAmount().compareTo(zero) < 0
        || terms.downPaymentAmount().compareTo(terms.principalAmount()) > 0
        || !regularTotal.isPositive()) {
      throw new InstallmentException("Failed to validate installment plan amounts");
    }
    if (terms.downPaymentAmount().isPositive() && terms.downPaymentDueDate() == null) {
      throw new InstallmentException("Failed to validate down payment due date");
    }
    if (!terms.downPaymentAmount().isPositive() && terms.downPaymentDueDate() != null) {
      throw new InstallmentException("Failed to validate unexpected down payment due date");
    }
    InstallmentAccountSplits.validate(terms);
    return terms;
  }

  static void validateAdvances(
      List<InstallmentPlan.Advance> advances, List<Installment> installments) {
    Set<UUID> advanced = new HashSet<>();
    Set<String> keys = new HashSet<>();
    for (InstallmentPlan.Advance advance : advances) {
      requireUniqueAdvanceKey(keys, advance.idempotencyKey());
      validateAdvanceInstallments(advance, installments, advanced);
    }
  }

  static void requireText(String value, int maxLength, String message) {
    if (value == null || value.isBlank() || value.length() > maxLength) {
      throw new InstallmentException(message);
    }
  }

  private static void requireUniqueAdvanceKey(Set<String> keys, String key) {
    if (!keys.add(key)) {
      throw new InstallmentException("Failed to validate duplicate anticipation key");
    }
  }

  private static void validateAdvanceInstallments(
      InstallmentPlan.Advance advance, List<Installment> installments, Set<UUID> advanced) {
    for (UUID id : advance.installmentIds()) {
      Installment installment = findInstallment(installments, id);
      if (!advanced.add(id) || !advance.advanceDate().isBefore(installment.dueDate())) {
        throw new InstallmentException("Failed to validate installment anticipation");
      }
    }
  }

  private static Installment findInstallment(List<Installment> installments, UUID id) {
    return installments.stream()
        .filter(installment -> installment.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new InstallmentException("Failed to find installment in plan"));
  }
}
