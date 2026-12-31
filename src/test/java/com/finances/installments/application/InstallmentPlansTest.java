package com.finances.installments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.installments.domain.Installment;
import com.finances.installments.domain.InstallmentException;
import com.finances.installments.domain.InstallmentPlan;
import com.finances.installments.domain.InstallmentPlanRepository;
import com.finances.installments.domain.InterestTreatment;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InstallmentPlansTest {

  private final InstallmentPlanRepository repository = mock(InstallmentPlanRepository.class);
  private final ObligationPort obligations = mock(ObligationPort.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final InstallmentPlans service =
      new InstallmentPlans(repository, obligations, accounting);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final LocalDate accrualDate = LocalDate.of(2026, 12, 1);

  private InstallmentPlans.NewPlan command() {
    return new InstallmentPlans.NewPlan(
        ObligationPort.Direction.PAYABLE,
        "Notebook",
        null,
        accrualDate,
        new InstallmentPlan.Terms(
            Money.brl("1200.00"),
            Money.brl("0.00"),
            Money.brl("200.00"),
            accrualDate,
            InterestTreatment.EMBEDDED),
        List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)),
        "plan-key",
        null,
        null);
  }

  @Test
  void createsLinkedObligationsAndReusesTheSameRequest() {
    when(obligations.create(eq(entityId), any(ObligationPort.NewObligation.class)))
        .thenAnswer(call -> ((ObligationPort.NewObligation) call.getArgument(1)).id());

    InstallmentPlan created = service.create(entityId, command());

    assertThat(created.installments()).hasSize(3);
    assertThat(created.installments()).allSatisfy(i -> assertThat(i.obligationId()).isNotNull());
    verify(obligations, org.mockito.Mockito.times(3))
        .create(eq(entityId), any(ObligationPort.NewObligation.class));
    verify(repository).add(created);

    when(repository.findByIdempotencyKey(entityId, "plan-key")).thenReturn(Optional.of(created));
    assertThat(service.create(entityId, command())).isSameAs(created);
    verify(repository, org.mockito.Mockito.times(1)).add(any(InstallmentPlan.class));
  }

  @Test
  void rejectsReusingPlanKeyWithDifferentTerms() {
    InstallmentPlan existing =
        InstallmentPlan.create(
            new InstallmentPlan.Metadata(
                UUID.randomUUID(),
                entityId,
                command().direction(),
                command().description(),
                null,
                accrualDate,
                "plan-key",
                null,
                null),
            command().terms(),
            command().dueDates(),
            List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
    when(repository.findByIdempotencyKey(entityId, "plan-key")).thenReturn(Optional.of(existing));
    InstallmentPlans.NewPlan changed =
        new InstallmentPlans.NewPlan(
            command().direction(),
            command().description(),
            null,
            accrualDate,
            new InstallmentPlan.Terms(
                Money.brl("1300.00"),
                Money.brl("0.00"),
                Money.brl("200.00"),
                accrualDate,
                InterestTreatment.EMBEDDED),
            command().dueDates(),
            "plan-key",
            null,
            null);

    assertThatThrownBy(() -> service.create(entityId, changed))
        .isInstanceOf(InstallmentException.class);
    verify(obligations, never()).create(any(), any());
  }

  @Test
  void createsPlanWithoutEntryAndRejectsMissingRenegotiationTarget() {
    when(obligations.create(eq(entityId), any(ObligationPort.NewObligation.class)))
        .thenAnswer(call -> ((ObligationPort.NewObligation) call.getArgument(1)).id());
    InstallmentPlans.NewPlan withoutEntry =
        new InstallmentPlans.NewPlan(
            ObligationPort.Direction.RECEIVABLE,
            "Serviço",
            null,
            accrualDate,
            new InstallmentPlan.Terms(
                Money.brl("100.00"),
                Money.brl("6.00"),
                Money.brl("0.00"),
                null,
                InterestTreatment.HIGHLIGHTED),
            List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)),
            "receivable-plan",
            null,
            null);

    InstallmentPlan created = service.create(entityId, withoutEntry);
    assertThat(created.installments()).hasSize(2);
    assertThat(created.installments())
        .allSatisfy(i -> assertThat(i.amount().isPositive()).isTrue());

    InstallmentPlans.NewPlan missingTarget =
        new InstallmentPlans.NewPlan(
            withoutEntry.direction(),
            withoutEntry.description(),
            null,
            accrualDate,
            withoutEntry.terms(),
            withoutEntry.dueDates(),
            "renegotiated-plan",
            UUID.randomUUID(),
            "Renegociação contratual");
    assertThatThrownBy(() -> service.create(entityId, missingTarget))
        .isInstanceOf(InstallmentException.class);
  }

  @Test
  void renegotiationCancelsOldObligationsAndKeepsTheOldPlan() {
    InstallmentPlan oldPlan =
        InstallmentPlan.create(
            new InstallmentPlan.Metadata(
                UUID.randomUUID(),
                entityId,
                command().direction(),
                command().description(),
                null,
                accrualDate,
                "old-plan",
                null,
                null),
            command().terms(),
            command().dueDates(),
            List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
    when(repository.findById(entityId, oldPlan.id())).thenReturn(Optional.of(oldPlan));
    when(obligations.create(eq(entityId), any(ObligationPort.NewObligation.class)))
        .thenAnswer(call -> ((ObligationPort.NewObligation) call.getArgument(1)).id());
    InstallmentPlans.NewPlan replacement =
        new InstallmentPlans.NewPlan(
            command().direction(),
            command().description(),
            null,
            accrualDate,
            command().terms(),
            command().dueDates(),
            "replacement-plan",
            oldPlan.id(),
            "Renegociação solicitada");

    InstallmentPlan created = service.create(entityId, replacement);

    assertThat(created.supersedesPlanId()).contains(oldPlan.id());
    assertThat(oldPlan.installments()).hasSize(3);
    verify(obligations, org.mockito.Mockito.times(3))
        .cancelObligation(eq(entityId), any(UUID.class), any(String.class));
    verify(repository).add(created);
  }

  @Test
  void doesNotPersistReplacementWhenOldObligationCannotBeCancelled() {
    InstallmentPlan oldPlan =
        InstallmentPlan.create(
            new InstallmentPlan.Metadata(
                UUID.randomUUID(),
                entityId,
                command().direction(),
                command().description(),
                null,
                accrualDate,
                "old-plan",
                null,
                null),
            command().terms(),
            command().dueDates(),
            List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
    when(repository.findById(entityId, oldPlan.id())).thenReturn(Optional.of(oldPlan));
    when(obligations.create(eq(entityId), any(ObligationPort.NewObligation.class)))
        .thenAnswer(call -> ((ObligationPort.NewObligation) call.getArgument(1)).id());
    doThrow(new RuntimeException("settled obligation"))
        .when(obligations)
        .cancelObligation(eq(entityId), any(UUID.class), any(String.class));
    InstallmentPlans.NewPlan replacement =
        new InstallmentPlans.NewPlan(
            command().direction(),
            command().description(),
            null,
            accrualDate,
            command().terms(),
            command().dueDates(),
            "replacement-plan",
            oldPlan.id(),
            "Renegociação solicitada");

    assertThatThrownBy(() -> service.create(entityId, replacement))
        .isInstanceOf(RuntimeException.class);
    verify(repository, never()).add(any());
  }

  @Test
  void rejectsGeneratedObligationDescriptionOverLimitBeforeSavingPlan() {
    when(obligations.create(eq(entityId), any(ObligationPort.NewObligation.class)))
        .thenAnswer(call -> ((ObligationPort.NewObligation) call.getArgument(1)).id());
    InstallmentPlans.NewPlan longDescription =
        new InstallmentPlans.NewPlan(
            command().direction(),
            "x".repeat(250),
            null,
            accrualDate,
            command().terms(),
            command().dueDates(),
            "long-description-plan",
            null,
            null);

    assertThatThrownBy(() -> service.create(entityId, longDescription))
        .isInstanceOf(InstallmentException.class);
    verify(repository, never()).add(any());
  }

  @Test
  void splitsInstallmentsAcrossAccountsAndChecksEntityOwnership() {
    UUID firstAccount = UUID.randomUUID();
    UUID secondAccount = UUID.randomUUID();
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                firstAccount, AccountCategory.LIABILITY,
                secondAccount, AccountCategory.LIABILITY));
    when(obligations.create(eq(entityId), any(ObligationPort.NewObligation.class)))
        .thenAnswer(call -> ((ObligationPort.NewObligation) call.getArgument(1)).id());
    InstallmentPlan.Terms splitTerms =
        new InstallmentPlan.Terms(
            Money.brl("200.00"),
            Money.brl("20.00"),
            Money.brl("20.00"),
            accrualDate,
            InterestTreatment.HIGHLIGHTED,
            List.of(
                new InstallmentPlan.AccountSplit(
                    firstAccount, Money.brl("100.00"), Money.brl("10.00"), Money.brl("10.00")),
                new InstallmentPlan.AccountSplit(
                    secondAccount, Money.brl("100.00"), Money.brl("10.00"), Money.brl("10.00"))));
    InstallmentPlans.NewPlan splitPlan =
        new InstallmentPlans.NewPlan(
            ObligationPort.Direction.PAYABLE,
            "Compra dividida",
            null,
            accrualDate,
            splitTerms,
            List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)),
            "split-plan",
            null,
            null);

    InstallmentPlan created = service.create(entityId, splitPlan);

    assertThat(created.installments()).hasSize(6);
    assertThat(created.installments())
        .extracting(Installment::paymentAccountId)
        .containsOnly(firstAccount, secondAccount);
    assertThat(created.totalAmount()).isEqualTo(Money.brl("220.00"));
    verify(obligations, org.mockito.Mockito.times(6))
        .create(eq(entityId), any(ObligationPort.NewObligation.class));

    UUID outsideAccount = UUID.randomUUID();
    InstallmentPlan.Terms invalidTerms =
        new InstallmentPlan.Terms(
            Money.brl("100.00"),
            Money.brl("0.00"),
            Money.brl("0.00"),
            null,
            InterestTreatment.EMBEDDED,
            List.of(
                new InstallmentPlan.AccountSplit(
                    outsideAccount, Money.brl("100.00"), Money.brl("0.00"), Money.brl("0.00"))));
    InstallmentPlans.NewPlan invalidAccountPlan =
        new InstallmentPlans.NewPlan(
            splitPlan.direction(),
            "Conta de outra entidade",
            null,
            accrualDate,
            invalidTerms,
            List.of(LocalDate.of(2027, 1, 1)),
            "outside-account-plan",
            null,
            null);
    assertThatThrownBy(() -> service.create(entityId, invalidAccountPlan))
        .isInstanceOf(InstallmentException.class);
  }

  @Test
  void anticipatesAndPersistsOnlyTheNewEvent() {
    InstallmentPlan plan =
        InstallmentPlan.create(
            new InstallmentPlan.Metadata(
                UUID.randomUUID(),
                entityId,
                command().direction(),
                command().description(),
                null,
                accrualDate,
                "plan-key",
                null,
                null),
            new InstallmentPlan.Terms(
                Money.brl("100.00"),
                Money.brl("0.00"),
                Money.brl("0.00"),
                null,
                InterestTreatment.EMBEDDED),
            List.of(LocalDate.of(2027, 1, 1)),
            List.of(UUID.randomUUID()));
    when(repository.findById(entityId, plan.id())).thenReturn(Optional.of(plan));
    UUID installmentId = plan.installments().get(0).id();
    LocalDate anticipationDate = LocalDate.of(2026, 12, 15);

    InstallmentPlan updated =
        service.anticipate(
            entityId,
            plan.id(),
            new InstallmentPlans.Anticipation(
                anticipationDate, List.of(installmentId), "Adiantar", "advance-key"));

    assertThat(updated.effectiveDueDate(installmentId)).isEqualTo(anticipationDate);
    assertThat(updated.installments().get(0).dueDate()).isEqualTo(LocalDate.of(2027, 1, 1));
    verify(repository).addAdvance(eq(entityId), eq(plan.id()), any(InstallmentPlan.Advance.class));

    when(repository.findById(entityId, plan.id())).thenReturn(Optional.of(updated));
    assertThat(
            service.anticipate(
                entityId,
                plan.id(),
                new InstallmentPlans.Anticipation(
                    anticipationDate, List.of(installmentId), "Adiantar", "advance-key")))
        .isSameAs(updated);
    verify(repository, org.mockito.Mockito.times(1))
        .addAdvance(eq(entityId), eq(plan.id()), any(InstallmentPlan.Advance.class));
  }

  @Test
  void rejectsAnticipationForMissingPlan() {
    UUID missingPlan = UUID.randomUUID();
    assertThatThrownBy(
            () ->
                service.anticipate(
                    entityId,
                    missingPlan,
                    new InstallmentPlans.Anticipation(
                        LocalDate.of(2026, 12, 15),
                        List.of(UUID.randomUUID()),
                        "Adiantar",
                        "advance-key")))
        .isInstanceOf(InstallmentException.class);
  }
}
