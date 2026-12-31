package com.finances.installments.infrastructure;

import com.finances.Money;
import com.finances.installments.domain.Installment;
import com.finances.installments.domain.InstallmentType;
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
@Table(name = "installment", schema = "installments")
class InstallmentJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID planId;
  private int sequenceNumber;

  @Enumerated(EnumType.STRING)
  private InstallmentType installmentType;

  private LocalDate dueDate;
  private BigDecimal principalAmount;
  private BigDecimal interestAmount;
  private String currency;
  private UUID obligationId;
  private UUID paymentAccountId;

  protected InstallmentJpaEntity() {
    // Exigido pelo JPA.
  }

  static InstallmentJpaEntity from(UUID entityId, UUID planId, Installment installment) {
    InstallmentJpaEntity entity = new InstallmentJpaEntity();
    entity.id = installment.id();
    entity.financialEntityId = entityId;
    entity.planId = planId;
    entity.sequenceNumber = installment.sequence();
    entity.installmentType = installment.type();
    entity.dueDate = installment.dueDate();
    entity.principalAmount = installment.principalAmount().amount();
    entity.interestAmount = installment.interestAmount().amount();
    entity.currency = installment.principalAmount().currency().getCurrencyCode();
    entity.obligationId = installment.obligationId();
    entity.paymentAccountId = installment.paymentAccountId();
    return entity;
  }

  Installment toDomain() {
    Currency unit = Currency.getInstance(currency);
    return new Installment(
        id,
        sequenceNumber,
        installmentType,
        dueDate,
        new Money(principalAmount, unit),
        new Money(interestAmount, unit),
        obligationId,
        paymentAccountId);
  }
}
