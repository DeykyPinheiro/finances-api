package com.finances.installments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.installments.domain.Installment;
import com.finances.installments.domain.InstallmentPlan;
import com.finances.installments.domain.InstallmentType;
import com.finances.installments.domain.InterestTreatment;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InstallmentJpaEntitiesTest {

  @Test
  void mapsPlanAndInstallmentValues() {
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    UUID obligationId = UUID.randomUUID();
    InstallmentPlan plan =
        InstallmentPlan.create(
            new InstallmentPlan.Metadata(
                UUID.randomUUID(),
                entityId,
                ObligationPort.Direction.PAYABLE,
                "Curso",
                null,
                LocalDate.of(2026, 12, 1),
                "plan-1",
                null,
                null),
            new InstallmentPlan.Terms(
                Money.brl("100.00"),
                Money.brl("5.00"),
                Money.brl("20.00"),
                LocalDate.of(2026, 12, 1),
                InterestTreatment.HIGHLIGHTED),
            List.of(LocalDate.of(2027, 1, 1)),
            List.of(UUID.randomUUID(), obligationId));

    InstallmentPlanJpaEntity restoredPlan = InstallmentPlanJpaEntity.from(plan);
    assertThat(restoredPlan.metadata()).isEqualTo(planMetadata(plan));
    assertThat(InstallmentPlan.termsForPersistedSchedule(restoredPlan.terms(), plan.installments()))
        .isEqualTo(plan.terms());

    Installment installment = plan.installments().get(1);
    Installment restoredInstallment =
        InstallmentJpaEntity.from(entityId.value(), plan.id(), installment).toDomain();
    assertThat(restoredInstallment).isEqualTo(installment);
    assertThat(restoredInstallment.type()).isEqualTo(InstallmentType.REGULAR);
  }

  @Test
  void mapsAdvanceAndItsLinkedInstallmentIds() {
    InstallmentPlan.Advance advance =
        new InstallmentPlan.Advance(
            UUID.randomUUID(),
            LocalDate.of(2026, 12, 15),
            List.of(UUID.randomUUID(), UUID.randomUUID()),
            "Pedido do cliente",
            "advance-1");
    InstallmentAdvanceJpaEntity entity =
        InstallmentAdvanceJpaEntity.from(UUID.randomUUID(), UUID.randomUUID(), advance);

    assertThat(entity.toDomain(advance.installmentIds())).isEqualTo(advance);
  }

  @Test
  void mapsPaymentAccountIdOnInstallment() {
    UUID accountId = UUID.randomUUID();
    Installment installment =
        new Installment(
            UUID.randomUUID(),
            1,
            InstallmentType.REGULAR,
            LocalDate.of(2027, 1, 1),
            Money.brl("45.00"),
            Money.brl("5.00"),
            UUID.randomUUID(),
            accountId);

    Installment restored =
        InstallmentJpaEntity.from(UUID.randomUUID(), UUID.randomUUID(), installment).toDomain();

    assertThat(restored).isEqualTo(installment);
  }

  private InstallmentPlan.Metadata planMetadata(InstallmentPlan plan) {
    return new InstallmentPlan.Metadata(
        plan.id(),
        plan.entityId(),
        plan.direction(),
        plan.description(),
        plan.originOperationId(),
        plan.accrualDate(),
        plan.idempotencyKey(),
        plan.supersedesPlanId().orElse(null),
        plan.renegotiationReason().orElse(null));
  }
}
