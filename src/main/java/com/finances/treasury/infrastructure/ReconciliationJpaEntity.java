package com.finances.treasury.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationItem;
import com.finances.treasury.domain.ReconciliationStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "reconciliation", schema = "treasury")
class ReconciliationJpaEntity {
  @Id private UUID id;
  private UUID financialEntityId;
  private UUID treasuryAccountId;
  private LocalDate periodFrom;
  private LocalDate periodTo;
  private BigDecimal externalAmount;
  private BigDecimal ledgerAmount;
  private BigDecimal differenceAmount;
  private String currency;
  private String reason;
  private String idempotencyKey;

  @OneToMany(mappedBy = "reconciliation", cascade = CascadeType.ALL)
  @OrderBy("sequenceNumber ASC")
  private List<ReconciliationItemJpaEntity> items = new ArrayList<>();

  protected ReconciliationJpaEntity() {
    // Exigido pelo JPA.
  }

  static ReconciliationJpaEntity from(Reconciliation reconciliation) {
    ReconciliationJpaEntity entity = new ReconciliationJpaEntity();
    entity.id = reconciliation.id();
    entity.financialEntityId = reconciliation.entityId().value();
    entity.treasuryAccountId = reconciliation.treasuryAccountId();
    entity.periodFrom = reconciliation.from();
    entity.periodTo = reconciliation.to();
    entity.externalAmount = reconciliation.externalClosingBalance().amount();
    entity.ledgerAmount = reconciliation.ledgerClosingBalance().amount();
    entity.differenceAmount = reconciliation.difference().amount();
    entity.currency = reconciliation.externalClosingBalance().currency().getCurrencyCode();
    entity.reason = reconciliation.reason();
    entity.idempotencyKey = reconciliation.idempotencyKey();
    reconciliation.items().stream()
        .map(item -> ReconciliationItemJpaEntity.from(entity, item, entity.currency))
        .forEach(entity.items::add);
    return entity;
  }

  Reconciliation toDomain() {
    Currency moneyCurrency = Currency.getInstance(currency);
    return new Reconciliation(
        id,
        new FinancialEntityId(financialEntityId),
        treasuryAccountId,
        periodFrom,
        periodTo,
        new Money(externalAmount, moneyCurrency),
        new Money(ledgerAmount, moneyCurrency),
        new Money(differenceAmount, moneyCurrency),
        reason,
        idempotencyKey,
        items.stream().map(ReconciliationItemJpaEntity::toDomain).toList());
  }

  UUID financialEntityId() {
    return financialEntityId;
  }
}

@Entity
@Table(name = "reconciliation_item", schema = "treasury")
class ReconciliationItemJpaEntity {
  @Id private UUID id;
  private UUID financialEntityId;

  @ManyToOne(optional = false)
  @JoinColumn(name = "reconciliation_id", nullable = false)
  private ReconciliationJpaEntity reconciliation;

  private int sequenceNumber;
  private String statementReference;
  private LocalDate statementDate;
  private BigDecimal statementAmount;
  private UUID journalEntryId;
  private BigDecimal ledgerAmount;
  private String currency;

  @Enumerated(EnumType.STRING)
  private ReconciliationStatus status;

  protected ReconciliationItemJpaEntity() {
    // Exigido pelo JPA.
  }

  static ReconciliationItemJpaEntity from(
      ReconciliationJpaEntity parent, ReconciliationItem item, String currency) {
    ReconciliationItemJpaEntity entity = new ReconciliationItemJpaEntity();
    entity.id = UUID.randomUUID();
    entity.financialEntityId = parent.financialEntityId();
    entity.reconciliation = parent;
    entity.sequenceNumber = item.sequence();
    entity.statementReference = item.statementReference();
    entity.statementDate = item.statementDate();
    entity.statementAmount = item.statementAmount().amount();
    entity.journalEntryId = item.journalEntryId();
    entity.ledgerAmount = item.ledgerAmount() == null ? null : item.ledgerAmount().amount();
    entity.currency = currency;
    entity.status = item.status();
    return entity;
  }

  ReconciliationItem toDomain() {
    Currency moneyCurrency = Currency.getInstance(currency);
    return new ReconciliationItem(
        sequenceNumber,
        statementReference,
        statementDate,
        new Money(statementAmount, moneyCurrency),
        journalEntryId,
        ledgerAmount == null ? null : new Money(ledgerAmount, moneyCurrency),
        status);
  }
}
