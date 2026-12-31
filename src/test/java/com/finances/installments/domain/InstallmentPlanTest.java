package com.finances.installments.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InstallmentPlanTest {

  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final LocalDate accrualDate = LocalDate.of(2026, 12, 1);

  private InstallmentPlan.Metadata metadata() {
    return new InstallmentPlan.Metadata(
        UUID.randomUUID(),
        entityId,
        ObligationPort.Direction.PAYABLE,
        "Computador",
        null,
        accrualDate,
        "plan-1",
        null,
        null);
  }

  @Test
  void distributesDownPaymentPrincipalAndInterestWithoutRemainderLoss() {
    InstallmentPlan.Terms terms =
        new InstallmentPlan.Terms(
            Money.brl("100.00"),
            Money.brl("9.00"),
            Money.brl("20.00"),
            accrualDate,
            InterestTreatment.HIGHLIGHTED);
    InstallmentPlan plan =
        InstallmentPlan.create(
            metadata(),
            terms,
            List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 1)),
            List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

    assertThat(plan.totalAmount()).isEqualTo(Money.brl("109.00"));
    assertThat(plan.installments()).hasSize(4);
    assertThat(plan.installments().get(0).type()).isEqualTo(InstallmentType.DOWN_PAYMENT);
    assertThat(plan.installments().get(0).amount()).isEqualTo(Money.brl("20.00"));
    assertThat(plan.installments().get(1).principalAmount()).isEqualTo(Money.brl("26.67"));
    assertThat(plan.installments().get(2).principalAmount()).isEqualTo(Money.brl("26.67"));
    assertThat(plan.installments().get(3).principalAmount()).isEqualTo(Money.brl("26.66"));
    assertThat(plan.installments())
        .extracting(Installment::amount)
        .containsExactly(
            Money.brl("20.00"), Money.brl("29.67"), Money.brl("29.67"), Money.brl("29.66"));
    assertThat(
            plan.installments().stream()
                .map(Installment::amount)
                .reduce(Money.zero(terms.principalAmount().currency()), Money::add))
        .isEqualTo(plan.totalAmount());
    assertThat(plan.installments()).allSatisfy(i -> assertThat(i.obligationId()).isNotNull());
  }

  @Test
  void anticipatesWithoutReplacingContractualDueDateAndIsIdempotent() {
    InstallmentPlan plan =
        InstallmentPlan.create(
            metadata(),
            new InstallmentPlan.Terms(
                Money.brl("90.00"),
                Money.brl("0.00"),
                Money.brl("0.00"),
                null,
                InterestTreatment.EMBEDDED),
            List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)),
            List.of(UUID.randomUUID(), UUID.randomUUID()));
    Installment installment = plan.installments().get(0);
    LocalDate advanceDate = LocalDate.of(2026, 12, 20);

    InstallmentPlan anticipated =
        plan.anticipate(advanceDate, List.of(installment.id()), "Pedido do cliente", "adv-1");

    assertThat(anticipated.installments().get(0).dueDate()).isEqualTo(installment.dueDate());
    assertThat(anticipated.effectiveDueDate(installment.id())).isEqualTo(advanceDate);
    assertThat(
            anticipated.anticipate(
                advanceDate, List.of(installment.id()), "Pedido do cliente", "adv-1"))
        .isSameAs(anticipated);
    assertThatThrownBy(
            () ->
                anticipated.anticipate(
                    advanceDate, List.of(installment.id()), "Outro motivo", "adv-1"))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                anticipated.anticipate(
                    advanceDate, List.of(installment.id()), "Novamente", "adv-2"))
        .isInstanceOf(InstallmentException.class);
  }

  @Test
  void rejectsInvalidTotalsDatesAndMissingObligationLinks() {
    InstallmentPlan.Terms terms =
        new InstallmentPlan.Terms(
            Money.brl("100.00"),
            Money.brl("0.00"),
            Money.brl("10.00"),
            accrualDate,
            InterestTreatment.EMBEDDED);

    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    terms,
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    terms,
                    List.of(LocalDate.of(2026, 11, 30)),
                    List.of(UUID.randomUUID(), UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("0.00"),
                        Money.brl("100.00"),
                        accrualDate,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID(), UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
  }

  @Test
  void rejectsInvalidTermsAndIncompleteRenegotiationMetadata() {
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("0.00"),
                        Money.brl("0.00"),
                        Money.brl("0.00"),
                        null,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("-1.00"),
                        Money.brl("0.00"),
                        null,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("0.00"),
                        Money.brl("10.00"),
                        null,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID(), UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("0.00"),
                        Money.brl("101.00"),
                        accrualDate,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID(), UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("0.00"),
                        Money.brl("100.00"),
                        accrualDate,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID(), UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    metadata(),
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("0.00"),
                        Money.brl("0.00"),
                        null,
                        InterestTreatment.EMBEDDED),
                    List.of(),
                    List.of()))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                InstallmentPlan.requiredInstallmentCount(
                    new InstallmentPlan.Terms(
                        Money.brl("0.01"),
                        Money.brl("0.00"),
                        Money.brl("0.00"),
                        null,
                        InterestTreatment.EMBEDDED),
                    2))
        .isInstanceOf(InstallmentException.class);

    InstallmentPlan.Metadata invalidMetadata =
        new InstallmentPlan.Metadata(
            UUID.randomUUID(),
            entityId,
            ObligationPort.Direction.PAYABLE,
            "Renegociado",
            null,
            accrualDate,
            "renegotiated",
            UUID.randomUUID(),
            null);
    assertThatThrownBy(
            () ->
                InstallmentPlan.create(
                    invalidMetadata,
                    new InstallmentPlan.Terms(
                        Money.brl("100.00"),
                        Money.brl("0.00"),
                        Money.brl("0.00"),
                        null,
                        InterestTreatment.EMBEDDED),
                    List.of(LocalDate.of(2027, 1, 1)),
                    List.of(UUID.randomUUID())))
        .isInstanceOf(InstallmentException.class);
  }

  @Test
  void rejectsInvalidAdvanceSelectionsAndInstallmentValues() {
    InstallmentPlan plan =
        InstallmentPlan.create(
            metadata(),
            new InstallmentPlan.Terms(
                Money.brl("100.00"),
                Money.brl("0.00"),
                Money.brl("0.00"),
                null,
                InterestTreatment.EMBEDDED),
            List.of(LocalDate.of(2027, 1, 1)),
            List.of(UUID.randomUUID()));
    Installment installment = plan.installments().get(0);

    assertThatThrownBy(
            () ->
                plan.anticipate(
                    LocalDate.of(2026, 11, 30), List.of(installment.id()), "Cedo", "adv"))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                plan.anticipate(installment.dueDate(), List.of(installment.id()), "No dia", "adv"))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                plan.anticipate(
                    LocalDate.of(2026, 12, 1), List.of(UUID.randomUUID()), "Outra", "adv"))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                new InstallmentPlan.Advance(
                    UUID.randomUUID(),
                    LocalDate.of(2026, 12, 1),
                    List.of(installment.id(), installment.id()),
                    "Duplicada",
                    "adv"))
        .isInstanceOf(InstallmentException.class);
    assertThatThrownBy(
            () ->
                new Installment(
                    UUID.randomUUID(),
                    0,
                    InstallmentType.REGULAR,
                    installment.dueDate(),
                    Money.brl("0.00"),
                    Money.brl("0.00"),
                    UUID.randomUUID()))
        .isInstanceOf(InstallmentException.class);
  }

  @Test
  void allocatesEachInstallmentAcrossDifferentAccountsWithoutChangingTotals() {
    UUID firstAccount = UUID.randomUUID();
    UUID secondAccount = UUID.randomUUID();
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
    List<UUID> obligationIds =
        java.util.stream.IntStream.range(0, 6).mapToObj(ignored -> UUID.randomUUID()).toList();
    InstallmentPlan plan =
        InstallmentPlan.create(
            metadata(),
            splitTerms,
            List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)),
            obligationIds);

    assertThat(plan.installments()).hasSize(6);
    assertThat(plan.installments())
        .extracting(Installment::paymentAccountId)
        .containsOnly(firstAccount, secondAccount);
    assertThat(plan.installments())
        .filteredOn(i -> i.paymentAccountId().equals(firstAccount))
        .hasSize(3);
    assertThat(plan.installments())
        .filteredOn(i -> i.paymentAccountId().equals(secondAccount))
        .hasSize(3);
    assertThat(
            plan.installments().stream()
                .map(Installment::amount)
                .reduce(Money.zero(splitTerms.principalAmount().currency()), Money::add))
        .isEqualTo(plan.totalAmount());
    assertThat(plan.installments()).allSatisfy(i -> assertThat(i.obligationId()).isNotNull());
  }

  @Test
  void acceptsInterestOnlyAccountSplit() {
    UUID interestAccount = UUID.randomUUID();
    UUID principalAccount = UUID.randomUUID();
    InstallmentPlan.Terms splitTerms =
        new InstallmentPlan.Terms(
            Money.brl("100.00"),
            Money.brl("1.00"),
            Money.brl("0.00"),
            null,
            InterestTreatment.HIGHLIGHTED,
            List.of(
                new InstallmentPlan.AccountSplit(
                    interestAccount, Money.brl("0.00"), Money.brl("0.01"), Money.brl("0.00")),
                new InstallmentPlan.AccountSplit(
                    principalAccount, Money.brl("100.00"), Money.brl("0.99"), Money.brl("0.00"))));

    InstallmentPlan plan =
        InstallmentPlan.create(
            metadata(),
            splitTerms,
            List.of(LocalDate.of(2027, 1, 1)),
            List.of(UUID.randomUUID(), UUID.randomUUID()));

    assertThat(plan.installments()).hasSize(2);
    assertThat(plan.installments())
        .filteredOn(i -> i.paymentAccountId().equals(interestAccount))
        .singleElement()
        .satisfies(i -> assertThat(i.amount()).isEqualTo(Money.brl("0.01")));
  }
}
