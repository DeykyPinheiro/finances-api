package com.finances.installments.domain;

import com.finances.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Cria e valida as parcelas calculadas pelos termos do plano. */
final class InstallmentSchedule {

  private InstallmentSchedule() {}

  static List<Installment> create(
      InstallmentPlan.Metadata metadata,
      InstallmentPlan.Terms terms,
      List<LocalDate> dueDates,
      List<UUID> obligationIds) {
    Objects.requireNonNull(dueDates, "dueDates");
    Objects.requireNonNull(obligationIds, "obligationIds");
    if (dueDates.isEmpty()) {
      throw new InstallmentException("Failed to create plan without regular installments");
    }
    int required = count(terms, dueDates.size());
    if (obligationIds.size() != required) {
      throw new InstallmentException("Failed to link an obligation to every installment");
    }
    validateScheduleDates(metadata, terms, dueDates);

    List<Installment> result = new ArrayList<>();
    int obligationIndex = 0;
    int sequence = 1;
    for (InstallmentPlan.AccountSplit split : splits(terms)) {
      if (split.downPaymentAmount().isPositive()) {
        result.add(
            createInstallment(
                sequence,
                InstallmentType.DOWN_PAYMENT,
                terms.downPaymentDueDate(),
                split.downPaymentAmount(),
                Money.zero(terms.principalAmount().currency()),
                obligationIds.get(obligationIndex),
                split.accountId()));
        sequence++;
        obligationIndex++;
      }
      Money regularPrincipal = split.principalAmount().subtract(split.downPaymentAmount());
      List<Money> principalParts = regularPrincipal.allocate(dueDates.size());
      List<Money> interestParts = split.interestAmount().allocate(dueDates.size());
      for (int i = 0; i < dueDates.size(); i++) {
        if (!principalParts.get(i).isPositive() && !interestParts.get(i).isPositive()) {
          continue;
        }
        result.add(
            createInstallment(
                sequence,
                InstallmentType.REGULAR,
                dueDates.get(i),
                principalParts.get(i),
                interestParts.get(i),
                obligationIds.get(obligationIndex),
                split.accountId()));
        sequence++;
        obligationIndex++;
      }
    }
    return List.copyOf(result);
  }

  private static Installment createInstallment(
      int sequence,
      InstallmentType type,
      LocalDate dueDate,
      Money principal,
      Money interest,
      UUID obligationId,
      UUID accountId) {
    return new Installment(
        UUID.randomUUID(), sequence, type, dueDate, principal, interest, obligationId, accountId);
  }

  private static void validateScheduleDates(
      InstallmentPlan.Metadata metadata, InstallmentPlan.Terms terms, List<LocalDate> dueDates) {
    InstallmentScheduleValidation.validateDueDates(
        metadata.accrualDate(), terms.downPaymentDueDate(), dueDates);
  }

  static int count(InstallmentPlan.Terms terms, int regularCount) {
    int result = 0;
    for (InstallmentPlan.AccountSplit split : splits(terms)) {
      if (split.downPaymentAmount().isPositive()) {
        result++;
      }
    }
    for (int index = 0; index < regularCount; index++) {
      boolean dateHasAmount = false;
      for (InstallmentPlan.AccountSplit split : splits(terms)) {
        Money regularPrincipal = split.principalAmount().subtract(split.downPaymentAmount());
        Money principalPart = regularPrincipal.allocate(regularCount).get(index);
        Money interestPart = split.interestAmount().allocate(regularCount).get(index);
        if (principalPart.isPositive() || interestPart.isPositive()) {
          dateHasAmount = true;
          result++;
        }
      }
      if (!dateHasAmount) {
        throw new InstallmentException("Failed to create a zero-valued installment date");
      }
    }
    return result;
  }

  private static List<InstallmentPlan.AccountSplit> splits(InstallmentPlan.Terms terms) {
    if (!terms.accountSplits().isEmpty()) {
      return terms.accountSplits();
    }
    return List.of(
        new InstallmentPlan.AccountSplit(
            null, terms.principalAmount(), terms.interestAmount(), terms.downPaymentAmount()));
  }

  static InstallmentPlan.Terms termsForPersistedSchedule(
      InstallmentPlan.Terms terms, List<Installment> installments) {
    boolean hasAccount = installments.stream().anyMatch(i -> i.paymentAccountId() != null);
    if (!hasAccount) {
      return terms;
    }
    if (installments.stream().anyMatch(i -> i.paymentAccountId() == null)) {
      throw new InstallmentException("Failed to validate mixed account assignments");
    }
    java.util.Map<UUID, Money[]> totals =
        new java.util.TreeMap<>(java.util.Comparator.comparing(UUID::toString));
    for (Installment installment : installments) {
      Money[] amounts =
          totals.computeIfAbsent(
              installment.paymentAccountId(),
              ignored ->
                  new Money[] {
                    Money.zero(terms.principalAmount().currency()),
                    Money.zero(terms.interestAmount().currency()),
                    Money.zero(terms.downPaymentAmount().currency())
                  });
      amounts[0] = amounts[0].add(installment.principalAmount());
      amounts[1] = amounts[1].add(installment.interestAmount());
      if (installment.type() == InstallmentType.DOWN_PAYMENT) {
        amounts[2] = amounts[2].add(installment.principalAmount());
      }
    }
    List<InstallmentPlan.AccountSplit> accountSplits =
        totals.entrySet().stream()
            .map(
                entry ->
                    new InstallmentPlan.AccountSplit(
                        entry.getKey(),
                        entry.getValue()[0],
                        entry.getValue()[1],
                        entry.getValue()[2]))
            .toList();
    return new InstallmentPlan.Terms(
        terms.principalAmount(),
        terms.interestAmount(),
        terms.downPaymentAmount(),
        terms.downPaymentDueDate(),
        terms.interestTreatment(),
        accountSplits);
  }

  static void validate(
      InstallmentPlan.Metadata metadata,
      InstallmentPlan.Terms terms,
      List<Installment> installments) {
    InstallmentScheduleValidation.validate(metadata, terms, installments);
  }
}
