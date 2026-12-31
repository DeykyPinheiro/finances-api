package com.finances.installments.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.installments.domain.InstallmentPlan;
import com.finances.installments.domain.InterestTreatment;
import com.finances.obligation.api.ObligationPort;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

@Entity
@Table(name = "installment_plan", schema = "installments")
@SuppressWarnings("PMD.TooManyFields")
class InstallmentPlanJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;

  @Enumerated(EnumType.STRING)
  private ObligationPort.Direction direction;

  private String description;
  private UUID originOperationId;
  private LocalDate accrualDate;
  private BigDecimal principalAmount;
  private BigDecimal interestAmount;
  private BigDecimal downPaymentAmount;
  private LocalDate downPaymentDueDate;

  @Enumerated(EnumType.STRING)
  private InterestTreatment interestTreatment;

  private String currency;
  private String idempotencyKey;
  private UUID supersedesPlanId;
  private String renegotiationReason;

  protected InstallmentPlanJpaEntity() {
    // Exigido pelo JPA.
  }

  static InstallmentPlanJpaEntity from(InstallmentPlan plan) {
    InstallmentPlanJpaEntity entity = new InstallmentPlanJpaEntity();
    entity.id = plan.id();
    entity.financialEntityId = plan.entityId().value();
    entity.direction = plan.direction();
    entity.description = plan.description();
    entity.originOperationId = plan.originOperationId();
    entity.accrualDate = plan.accrualDate();
    entity.principalAmount = plan.terms().principalAmount().amount();
    entity.interestAmount = plan.terms().interestAmount().amount();
    entity.downPaymentAmount = plan.terms().downPaymentAmount().amount();
    entity.downPaymentDueDate = plan.terms().downPaymentDueDate();
    entity.interestTreatment = plan.terms().interestTreatment();
    entity.currency = plan.terms().principalAmount().currency().getCurrencyCode();
    entity.idempotencyKey = plan.idempotencyKey();
    entity.supersedesPlanId = plan.supersedesPlanId().orElse(null);
    entity.renegotiationReason = plan.renegotiationReason().orElse(null);
    return entity;
  }

  InstallmentPlan.Metadata metadata() {
    return new InstallmentPlan.Metadata(
        id,
        new FinancialEntityId(financialEntityId),
        direction,
        description,
        originOperationId,
        accrualDate,
        idempotencyKey,
        supersedesPlanId,
        renegotiationReason);
  }

  InstallmentPlan.Terms terms() {
    Currency unit = Currency.getInstance(currency);
    return new InstallmentPlan.Terms(
        new Money(principalAmount, unit),
        new Money(interestAmount, unit),
        new Money(downPaymentAmount, unit),
        downPaymentDueDate,
        interestTreatment);
  }
}
