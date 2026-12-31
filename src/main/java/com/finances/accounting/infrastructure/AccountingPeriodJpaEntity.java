package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.AccountingPeriod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

@Entity
@Table(name = "accounting_period", schema = "accounting")
class AccountingPeriodJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;

  @Column(name = "period_code", length = 7, nullable = false)
  private String periodCode;

  @Enumerated(EnumType.STRING)
  private AccountingPeriod.Status status;

  private Instant changedAt;
  private String reason;

  protected AccountingPeriodJpaEntity() {
    // Exigido pelo JPA.
  }

  static AccountingPeriodJpaEntity from(AccountingPeriod accountingPeriod) {
    AccountingPeriodJpaEntity e = new AccountingPeriodJpaEntity();
    e.id = accountingPeriod.id();
    e.financialEntityId = accountingPeriod.entityId().value();
    e.periodCode = accountingPeriod.period().toString();
    e.status = accountingPeriod.status();
    e.changedAt = accountingPeriod.changedAt();
    e.reason = accountingPeriod.reason();
    return e;
  }

  AccountingPeriod toDomain() {
    return new AccountingPeriod(
        id,
        new FinancialEntityId(financialEntityId),
        YearMonth.parse(periodCode),
        status,
        changedAt,
        reason);
  }
}
