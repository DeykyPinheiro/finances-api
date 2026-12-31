package com.finances.installments.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.api.AccountingPort;
import com.finances.installments.domain.InstallmentException;
import com.finances.installments.domain.InstallmentPlan;
import com.finances.installments.domain.InstallmentPlanRepository;
import com.finances.installments.domain.InstallmentType;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InstallmentPlans {

  public record NewPlan(
      ObligationPort.Direction direction,
      String description,
      UUID originOperationId,
      LocalDate accrualDate,
      InstallmentPlan.Terms terms,
      List<LocalDate> dueDates,
      String idempotencyKey,
      UUID supersedesPlanId,
      String renegotiationReason) {
    public NewPlan {
      dueDates = dueDates == null ? null : List.copyOf(dueDates);
    }
  }

  public record Anticipation(
      LocalDate date, List<UUID> installmentIds, String reason, String idempotencyKey) {
    public Anticipation {
      installmentIds = installmentIds == null ? null : List.copyOf(installmentIds);
    }
  }

  private final InstallmentPlanRepository repository;
  private final ObligationPort obligations;
  private final AccountingPort accounting;

  public InstallmentPlans(
      InstallmentPlanRepository repository, ObligationPort obligations, AccountingPort accounting) {
    this.repository = repository;
    this.obligations = obligations;
    this.accounting = accounting;
  }

  public InstallmentPlan create(FinancialEntityId entityId, NewPlan command) {
    Objects.requireNonNull(command, "command");
    var existing = repository.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (existing.isPresent()) {
      return requireSameRequest(existing.get(), command);
    }
    if (command.supersedesPlanId() != null
        && repository.findById(entityId, command.supersedesPlanId()).isEmpty()) {
      throw new InstallmentException("Failed to find plan being renegotiated");
    }
    requireKnownPaymentAccounts(entityId, command.terms());
    InstallmentPlan plan = buildPlan(entityId, command);
    createLinkedObligations(entityId, command, plan);
    cancelSupersededObligations(entityId, command, plan);
    repository.add(plan);
    return plan;
  }

  private InstallmentPlan buildPlan(FinancialEntityId entityId, NewPlan command) {
    UUID planId = UUID.randomUUID();
    int count =
        InstallmentPlan.requiredInstallmentCount(command.terms(), command.dueDates().size());
    List<UUID> obligationIds =
        java.util.stream.IntStream.range(0, count).mapToObj(ignored -> UUID.randomUUID()).toList();
    InstallmentPlan.Metadata metadata =
        new InstallmentPlan.Metadata(
            planId,
            entityId,
            command.direction(),
            command.description(),
            command.originOperationId(),
            command.accrualDate(),
            command.idempotencyKey(),
            command.supersedesPlanId(),
            command.renegotiationReason());
    return InstallmentPlan.create(metadata, command.terms(), command.dueDates(), obligationIds);
  }

  private void requireKnownPaymentAccounts(
      FinancialEntityId entityId, InstallmentPlan.Terms terms) {
    if (terms.accountSplits().isEmpty()) {
      return;
    }
    var knownAccounts = accounting.accountCategories(entityId).keySet();
    boolean allKnown =
        terms.accountSplits().stream().allMatch(split -> knownAccounts.contains(split.accountId()));
    if (!allKnown) {
      throw new InstallmentException("Failed to find payment account in financial entity");
    }
  }

  private void createLinkedObligations(
      FinancialEntityId entityId, NewPlan command, InstallmentPlan plan) {
    int regularSequence = 0;
    for (var installment : plan.installments()) {
      if (installment.type() == InstallmentType.REGULAR) {
        regularSequence++;
      }
      String label = installmentLabel(installment.type(), regularSequence);
      String description = command.description() + " - " + label;
      if (description.length() > 255) {
        throw new InstallmentException(
            "Failed to validate generated obligation description length");
      }
      obligations.create(
          entityId,
          new ObligationPort.NewObligation(
              installment.obligationId(),
              command.direction(),
              description,
              command.originOperationId(),
              command.accrualDate(),
              installment.dueDate(),
              installment.amount(),
              "installment-plan:" + plan.id() + ":" + installment.sequence()));
    }
  }

  private void cancelSupersededObligations(
      FinancialEntityId entityId, NewPlan command, InstallmentPlan plan) {
    if (command.supersedesPlanId() == null) {
      return;
    }
    InstallmentPlan superseded = require(entityId, command.supersedesPlanId());
    for (var installment : superseded.installments()) {
      obligations.cancelObligation(
          entityId, installment.obligationId(), "Substituída pelo plano " + plan.id());
    }
  }

  private String installmentLabel(InstallmentType type, int sequence) {
    if (type == InstallmentType.DOWN_PAYMENT) {
      return "Entrada";
    }
    return "Parcela " + sequence;
  }

  public InstallmentPlan anticipate(FinancialEntityId entityId, UUID planId, Anticipation command) {
    Objects.requireNonNull(command, "command");
    InstallmentPlan current = require(entityId, planId);
    Optional<InstallmentPlan.Advance> existing = current.advanceByKey(command.idempotencyKey());
    if (existing.isPresent()) {
      return current.anticipate(
          command.date(), command.installmentIds(), command.reason(), command.idempotencyKey());
    }
    InstallmentPlan updated =
        current.anticipate(
            command.date(), command.installmentIds(), command.reason(), command.idempotencyKey());
    repository.addAdvance(entityId, planId, updated.advances().get(updated.advances().size() - 1));
    return updated;
  }

  @Transactional(readOnly = true)
  public Optional<InstallmentPlan> find(FinancialEntityId entityId, UUID planId) {
    return repository.findById(entityId, planId);
  }

  private InstallmentPlan require(FinancialEntityId entityId, UUID id) {
    return repository
        .findById(entityId, id)
        .orElseThrow(() -> new InstallmentException("Failed to find installment plan"));
  }

  private static InstallmentPlan requireSameRequest(InstallmentPlan plan, NewPlan command) {
    boolean same =
        plan.direction() == command.direction()
            && plan.description().equals(command.description())
            && Objects.equals(plan.originOperationId(), command.originOperationId())
            && plan.accrualDate().equals(command.accrualDate())
            && plan.terms().equals(command.terms())
            && plan.installments().stream()
                .filter(i -> i.type() == InstallmentType.REGULAR)
                .map(com.finances.installments.domain.Installment::dueDate)
                .distinct()
                .toList()
                .equals(command.dueDates())
            && Objects.equals(plan.supersedesPlanId().orElse(null), command.supersedesPlanId())
            && Objects.equals(
                plan.renegotiationReason().orElse(null), command.renegotiationReason());
    if (!same) {
      throw new InstallmentException("Failed to reuse plan key with a different request");
    }
    return plan;
  }
}
