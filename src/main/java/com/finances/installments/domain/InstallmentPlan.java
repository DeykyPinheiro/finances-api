package com.finances.installments.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Cronograma contratado. Parcelas e antecipações são imutáveis e preservam as datas originais. */
public final class InstallmentPlan {

  public record Metadata(
      UUID id,
      FinancialEntityId entityId,
      ObligationPort.Direction direction,
      String description,
      UUID originOperationId,
      LocalDate accrualDate,
      String idempotencyKey,
      UUID supersedesPlanId,
      String renegotiationReason) {}

  /** Valores-base informados no contrato antes do rateio. */
  public record Terms(
      Money principalAmount,
      Money interestAmount,
      Money downPaymentAmount,
      LocalDate downPaymentDueDate,
      InterestTreatment interestTreatment,
      List<AccountSplit> accountSplits) {
    public Terms(
        Money principalAmount,
        Money interestAmount,
        Money downPaymentAmount,
        LocalDate downPaymentDueDate,
        InterestTreatment interestTreatment) {
      this(
          principalAmount,
          interestAmount,
          downPaymentAmount,
          downPaymentDueDate,
          interestTreatment,
          List.of());
    }

    public Terms {
      accountSplits =
          accountSplits == null
              ? List.of()
              : List.copyOf(
                  accountSplits.stream()
                      .sorted(
                          java.util.Comparator.nullsLast(
                              java.util.Comparator.comparing(
                                  split ->
                                      split == null || split.accountId() == null
                                          ? ""
                                          : split.accountId().toString())))
                      .toList());
    }
  }

  /** Parcela do valor do contrato atribuída a uma conta ou cartão da entidade. */
  public record AccountSplit(
      UUID accountId, Money principalAmount, Money interestAmount, Money downPaymentAmount) {}

  /** A antecipação muda a data efetiva, mas preserva o vencimento contratado. */
  public record Advance(
      UUID id,
      LocalDate advanceDate,
      List<UUID> installmentIds,
      String reason,
      String idempotencyKey) {
    public Advance {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(advanceDate, "advanceDate");
      installmentIds = List.copyOf(installmentIds);
      InstallmentPlanRules.requireText(reason, 255, "Failed to validate anticipation reason");
      InstallmentPlanRules.requireText(
          idempotencyKey, 100, "Failed to validate anticipation idempotency key");
      if (installmentIds.isEmpty()
          || new java.util.HashSet<>(installmentIds).size() != installmentIds.size()) {
        throw new InstallmentException("Failed to validate anticipated installments");
      }
    }
  }

  private final Metadata metadata;
  private final Terms terms;
  private final List<Installment> installments;
  private final List<Advance> advances;

  private InstallmentPlan(
      Metadata metadata, Terms terms, List<Installment> installments, List<Advance> advances) {
    this.metadata = InstallmentPlanRules.validateMetadata(metadata);
    this.terms = InstallmentPlanRules.validateTerms(terms);
    this.installments = List.copyOf(installments);
    this.advances = List.copyOf(advances);
    InstallmentSchedule.validate(this.metadata, this.terms, this.installments);
    InstallmentPlanRules.validateAdvances(this.advances, this.installments);
  }

  public static InstallmentPlan create(
      Metadata metadata, Terms terms, List<LocalDate> dueDates, List<UUID> obligationIds) {
    Metadata validMetadata = InstallmentPlanRules.validateMetadata(metadata);
    Terms validTerms = InstallmentPlanRules.validateTerms(terms);
    List<Installment> schedule =
        InstallmentSchedule.create(validMetadata, validTerms, dueDates, obligationIds);
    return new InstallmentPlan(validMetadata, validTerms, schedule, List.of());
  }

  public static int requiredInstallmentCount(Terms terms, int regularCount) {
    Terms validTerms = InstallmentPlanRules.validateTerms(terms);
    if (regularCount < 1) {
      throw new InstallmentException("Failed to create plan without regular installments");
    }
    return InstallmentSchedule.count(validTerms, regularCount);
  }

  public static Terms termsForPersistedSchedule(Terms terms, List<Installment> installments) {
    return InstallmentSchedule.termsForPersistedSchedule(terms, installments);
  }

  public static InstallmentPlan reconstitute(
      Metadata metadata, Terms terms, List<Installment> installments, List<Advance> advances) {
    return new InstallmentPlan(metadata, terms, installments, advances);
  }

  public InstallmentPlan anticipate(
      LocalDate date, List<UUID> installmentIds, String reason, String idempotencyKey) {
    Advance advance = new Advance(UUID.randomUUID(), date, installmentIds, reason, idempotencyKey);
    Optional<Advance> duplicate = advanceByKey(idempotencyKey);
    if (duplicate.isPresent()) {
      if (!duplicate.get().advanceDate().equals(date)
          || !duplicate.get().installmentIds().equals(advance.installmentIds())
          || !duplicate.get().reason().equals(reason)) {
        throw new InstallmentException("Failed to reuse anticipation key with a different request");
      }
      return this;
    }
    requireKnownInstallments(installmentIds);
    for (UUID installmentId : installmentIds) {
      validateAnticipationDate(date, installment(installmentId));
      requireNotAlreadyAnticipated(installmentId);
    }
    List<Advance> next = new ArrayList<>(advances);
    next.add(advance);
    return new InstallmentPlan(metadata, terms, installments, next);
  }

  public LocalDate effectiveDueDate(UUID installmentId) {
    Installment installment = installment(installmentId);
    return advances.stream()
        .filter(a -> a.installmentIds().contains(installmentId))
        .map(Advance::advanceDate)
        .findFirst()
        .orElse(installment.dueDate());
  }

  public Optional<Advance> advanceByKey(String key) {
    return advances.stream().filter(a -> a.idempotencyKey().equals(key)).findFirst();
  }

  public UUID id() {
    return metadata.id();
  }

  public FinancialEntityId entityId() {
    return metadata.entityId();
  }

  public ObligationPort.Direction direction() {
    return metadata.direction();
  }

  public String description() {
    return metadata.description();
  }

  public UUID originOperationId() {
    return metadata.originOperationId();
  }

  public LocalDate accrualDate() {
    return metadata.accrualDate();
  }

  public String idempotencyKey() {
    return metadata.idempotencyKey();
  }

  public Optional<UUID> supersedesPlanId() {
    return Optional.ofNullable(metadata.supersedesPlanId());
  }

  public Optional<String> renegotiationReason() {
    return Optional.ofNullable(metadata.renegotiationReason());
  }

  public Terms terms() {
    return terms;
  }

  public List<Installment> installments() {
    return installments;
  }

  public List<Advance> advances() {
    return advances;
  }

  public Money totalAmount() {
    return terms.principalAmount().add(terms.interestAmount());
  }

  private Installment installment(UUID id) {
    return installments.stream()
        .filter(i -> i.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new InstallmentException("Failed to find installment in plan"));
  }

  private void requireKnownInstallments(List<UUID> installmentIds) {
    if (!installments.stream().map(Installment::id).toList().containsAll(installmentIds)) {
      throw new InstallmentException("Failed to anticipate an installment outside this plan");
    }
  }

  private void validateAnticipationDate(LocalDate date, Installment installment) {
    if (date.isBefore(metadata.accrualDate()) || !date.isBefore(installment.dueDate())) {
      throw new InstallmentException("Failed to anticipate installment outside its date range");
    }
  }

  private void requireNotAlreadyAnticipated(UUID installmentId) {
    if (advances.stream().anyMatch(a -> a.installmentIds().contains(installmentId))) {
      throw new InstallmentException("Failed to anticipate an installment more than once");
    }
  }
}
