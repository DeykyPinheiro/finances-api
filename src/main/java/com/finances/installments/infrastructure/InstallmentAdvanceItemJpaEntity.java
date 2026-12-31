package com.finances.installments.infrastructure;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "installment_advance_item", schema = "installments")
class InstallmentAdvanceItemJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID advanceId;
  private UUID installmentId;
  private int sequenceNumber;

  protected InstallmentAdvanceItemJpaEntity() {
    // Exigido pelo JPA.
  }

  static InstallmentAdvanceItemJpaEntity create(
      UUID entityId, UUID advanceId, UUID installmentId, int sequenceNumber) {
    InstallmentAdvanceItemJpaEntity entity = new InstallmentAdvanceItemJpaEntity();
    entity.id = UUID.randomUUID();
    entity.financialEntityId = entityId;
    entity.advanceId = advanceId;
    entity.installmentId = installmentId;
    entity.sequenceNumber = sequenceNumber;
    return entity;
  }

  UUID installmentId() {
    return installmentId;
  }
}
