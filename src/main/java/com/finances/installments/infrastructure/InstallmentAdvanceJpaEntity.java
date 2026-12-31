package com.finances.installments.infrastructure;

import com.finances.installments.domain.InstallmentPlan;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "installment_advance", schema = "installments")
class InstallmentAdvanceJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID planId;
  private LocalDate advanceDate;
  private String reason;
  private String idempotencyKey;

  protected InstallmentAdvanceJpaEntity() {
    // Exigido pelo JPA.
  }

  static InstallmentAdvanceJpaEntity from(
      UUID entityId, UUID planId, InstallmentPlan.Advance advance) {
    InstallmentAdvanceJpaEntity entity = new InstallmentAdvanceJpaEntity();
    entity.id = advance.id();
    entity.financialEntityId = entityId;
    entity.planId = planId;
    entity.advanceDate = advance.advanceDate();
    entity.reason = advance.reason();
    entity.idempotencyKey = advance.idempotencyKey();
    return entity;
  }

  InstallmentPlan.Advance toDomain(java.util.List<UUID> installmentIds) {
    return new InstallmentPlan.Advance(id, advanceDate, installmentIds, reason, idempotencyKey);
  }

  UUID id() {
    return id;
  }
}
