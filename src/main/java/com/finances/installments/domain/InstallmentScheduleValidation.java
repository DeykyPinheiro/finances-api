package com.finances.installments.domain;

import com.finances.Money;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Valida as invariantes das parcelas e seus vencimentos. */
final class InstallmentScheduleValidation {

  private InstallmentScheduleValidation() {}

  static void validate(
      InstallmentPlan.Metadata metadata,
      InstallmentPlan.Terms terms,
      List<Installment> installments) {
    requireNonEmpty(installments);
    validateUniqueIdsAndSequences(installments);
    validateInstallmentDates(metadata, installments);
    validateDownPayment(terms, installments);
    validateTotals(terms, installments);
    validateObligationLinks(installments);
    validateAccountAssignments(installments);
  }

  static void validateDueDates(
      LocalDate accrualDate, LocalDate downPaymentDate, List<LocalDate> dueDates) {
    if (downPaymentDate != null && downPaymentDate.isBefore(accrualDate)) {
      throw new InstallmentException("Failed to validate down payment due date");
    }
    LocalDate previous = downPaymentDate != null ? downPaymentDate : accrualDate;
    for (LocalDate dueDate : dueDates) {
      Objects.requireNonNull(dueDate, "dueDate");
      if (dueDate.isBefore(accrualDate) || !dueDate.isAfter(previous)) {
        throw new InstallmentException("Failed to validate installment due date order");
      }
      previous = dueDate;
    }
  }

  private static void validateUniqueIdsAndSequences(List<Installment> installments) {
    Set<UUID> ids = new HashSet<>();
    Set<Integer> sequences = new HashSet<>();
    for (Installment installment : installments) {
      if (!ids.add(installment.id()) || !sequences.add(installment.sequence())) {
        throw new InstallmentException("Failed to validate duplicate installment identity");
      }
      if (installment.sequence() > installments.size()) {
        throw new InstallmentException("Failed to validate installment sequence");
      }
    }
  }

  private static void validateInstallmentDates(
      InstallmentPlan.Metadata metadata, List<Installment> installments) {
    for (Installment installment : installments) {
      if (installment.dueDate().isBefore(metadata.accrualDate())) {
        throw new InstallmentException("Failed to validate installment due date");
      }
    }
  }

  private static void validateDownPayment(
      InstallmentPlan.Terms terms, List<Installment> installments) {
    List<Installment> downPayments =
        installments.stream().filter(i -> i.type() == InstallmentType.DOWN_PAYMENT).toList();
    Money amount = Money.zero(terms.principalAmount().currency());
    for (Installment installment : downPayments) {
      amount = amount.add(installment.principalAmount());
    }
    if (!amount.equals(terms.downPaymentAmount())) {
      throw new InstallmentException("Failed to validate down payment schedule");
    }
    if (downPayments.stream().anyMatch(i -> !matchesDownPayment(i, terms))) {
      throw new InstallmentException("Failed to validate down payment values");
    }
  }

  private static boolean matchesDownPayment(Installment installment, InstallmentPlan.Terms terms) {
    return installment.interestAmount().equals(Money.zero(terms.interestAmount().currency()))
        && installment.dueDate().equals(terms.downPaymentDueDate());
  }

  private static void validateTotals(InstallmentPlan.Terms terms, List<Installment> installments) {
    Money principal = Money.zero(terms.principalAmount().currency());
    Money interest = Money.zero(terms.principalAmount().currency());
    for (Installment installment : installments) {
      principal = principal.add(installment.principalAmount());
      interest = interest.add(installment.interestAmount());
    }
    if (!principal.equals(terms.principalAmount()) || !interest.equals(terms.interestAmount())) {
      throw new InstallmentException("Failed to validate installment totals against plan terms");
    }
  }

  private static void validateObligationLinks(List<Installment> installments) {
    if (installments.stream().map(Installment::obligationId).distinct().count()
        != installments.size()) {
      throw new InstallmentException("Failed to link duplicate obligations to installments");
    }
  }

  private static void validateAccountAssignments(List<Installment> installments) {
    boolean assigned = installments.stream().anyMatch(i -> i.paymentAccountId() != null);
    boolean unassigned = installments.stream().anyMatch(i -> i.paymentAccountId() == null);
    if (assigned && unassigned) {
      throw new InstallmentException("Failed to validate mixed account assignments");
    }
  }

  private static void requireNonEmpty(List<Installment> installments) {
    if (installments.isEmpty()) {
      throw new InstallmentException("Failed to validate empty installment schedule");
    }
  }
}
