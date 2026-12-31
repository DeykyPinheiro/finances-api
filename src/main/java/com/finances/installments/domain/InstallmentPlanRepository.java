package com.finances.installments.domain;

import com.finances.FinancialEntityId;
import java.util.Optional;
import java.util.UUID;

public interface InstallmentPlanRepository {

  Optional<InstallmentPlan> findById(FinancialEntityId entityId, UUID id);

  Optional<InstallmentPlan> findByIdempotencyKey(FinancialEntityId entityId, String key);

  Optional<Installment> findInstallment(FinancialEntityId entityId, UUID installmentId);

  Optional<Installment> findInstallmentByObligation(FinancialEntityId entityId, UUID obligationId);

  void add(InstallmentPlan plan);

  void addAdvance(FinancialEntityId entityId, UUID planId, InstallmentPlan.Advance advance);
}
