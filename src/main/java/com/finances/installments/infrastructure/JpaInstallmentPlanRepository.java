package com.finances.installments.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.installments.domain.InstallmentPlan;
import com.finances.installments.domain.InstallmentPlanRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaInstallmentPlanRepository implements InstallmentPlanRepository {

  private static final String PLAN_BY_ID =
      "from InstallmentPlanJpaEntity p where p.financialEntityId = :entity and p.id = :id";
  private static final String PLAN_BY_KEY =
      "from InstallmentPlanJpaEntity p where p.financialEntityId = :entity"
          + " and p.idempotencyKey = :key";

  private final EntityManager entityManager;

  JpaInstallmentPlanRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<InstallmentPlan> findById(FinancialEntityId entityId, UUID id) {
    return find(PLAN_BY_ID, entityId, "id", id);
  }

  @Override
  public Optional<InstallmentPlan> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return find(PLAN_BY_KEY, entityId, "key", key);
  }

  @Override
  public Optional<com.finances.installments.domain.Installment> findInstallment(
      FinancialEntityId entityId, UUID installmentId) {
    return findInstallment("i.id = :value", entityId, installmentId);
  }

  @Override
  public Optional<com.finances.installments.domain.Installment> findInstallmentByObligation(
      FinancialEntityId entityId, UUID obligationId) {
    return findInstallment("i.obligationId = :value", entityId, obligationId);
  }

  @Override
  public void add(InstallmentPlan plan) {
    entityManager.persist(InstallmentPlanJpaEntity.from(plan));
    plan.installments().stream()
        .map(i -> InstallmentJpaEntity.from(plan.entityId().value(), plan.id(), i))
        .forEach(entityManager::persist);
  }

  @Override
  public void addAdvance(FinancialEntityId entityId, UUID planId, InstallmentPlan.Advance advance) {
    entityManager.persist(InstallmentAdvanceJpaEntity.from(entityId.value(), planId, advance));
    java.util.stream.IntStream.range(0, advance.installmentIds().size())
        .mapToObj(
            index ->
                InstallmentAdvanceItemJpaEntity.create(
                    entityId.value(), advance.id(), advance.installmentIds().get(index), index + 1))
        .forEach(entityManager::persist);
  }

  private Optional<InstallmentPlan> find(
      String query, FinancialEntityId entityId, String parameter, Object value) {
    return entityManager
        .createQuery(query, InstallmentPlanJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter(parameter, value)
        .getResultStream()
        .findFirst()
        .map(this::toDomain);
  }

  private Optional<com.finances.installments.domain.Installment> findInstallment(
      String criteria, FinancialEntityId entityId, UUID value) {
    return entityManager
        .createQuery(
            "from InstallmentJpaEntity i where i.financialEntityId = :entity and " + criteria,
            InstallmentJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("value", value)
        .getResultStream()
        .findFirst()
        .map(InstallmentJpaEntity::toDomain);
  }

  private InstallmentPlan toDomain(InstallmentPlanJpaEntity entity) {
    UUID entityId = entity.metadata().entityId().value();
    UUID planId = entity.metadata().id();
    List<InstallmentJpaEntity> installmentEntities =
        entityManager
            .createQuery(
                "from InstallmentJpaEntity i where i.financialEntityId = :entity"
                    + " and i.planId = :plan order by i.sequenceNumber",
                InstallmentJpaEntity.class)
            .setParameter("entity", entityId)
            .setParameter("plan", planId)
            .getResultList();
    List<InstallmentAdvanceJpaEntity> advanceEntities =
        entityManager
            .createQuery(
                "from InstallmentAdvanceJpaEntity a where a.financialEntityId = :entity"
                    + " and a.planId = :plan order by a.advanceDate, a.id",
                InstallmentAdvanceJpaEntity.class)
            .setParameter("entity", entityId)
            .setParameter("plan", planId)
            .getResultList();
    List<InstallmentPlan.Advance> advances =
        advanceEntities.stream()
            .map(advance -> advance.toDomain(installmentIds(entityId, advance)))
            .toList();
    List<com.finances.installments.domain.Installment> installments =
        installmentEntities.stream().map(InstallmentJpaEntity::toDomain).toList();
    return InstallmentPlan.reconstitute(
        entity.metadata(),
        InstallmentPlan.termsForPersistedSchedule(entity.terms(), installments),
        installments,
        advances);
  }

  private List<UUID> installmentIds(UUID entityId, InstallmentAdvanceJpaEntity advance) {
    return entityManager
        .createQuery(
            "from InstallmentAdvanceItemJpaEntity i where i.financialEntityId = :entity"
                + " and i.advanceId = :advance order by i.sequenceNumber",
            InstallmentAdvanceItemJpaEntity.class)
        .setParameter("entity", entityId)
        .setParameter("advance", advance.id())
        .getResultList()
        .stream()
        .map(InstallmentAdvanceItemJpaEntity::installmentId)
        .toList();
  }
}
