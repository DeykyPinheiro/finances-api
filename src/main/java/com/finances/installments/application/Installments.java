package com.finances.installments.application;

import com.finances.FinancialEntityId;
import com.finances.installments.api.InstallmentPort;
import com.finances.installments.domain.InstallmentPlanRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Installments implements InstallmentPort {

  private final InstallmentPlanRepository repository;

  public Installments(InstallmentPlanRepository repository) {
    this.repository = repository;
  }

  @Override
  public Optional<InstallmentDetails> findById(FinancialEntityId entityId, UUID installmentId) {
    return repository.findInstallment(entityId, installmentId).map(Installments::details);
  }

  @Override
  public Optional<InstallmentDetails> findByObligationId(
      FinancialEntityId entityId, UUID obligationId) {
    return repository
        .findInstallmentByObligation(entityId, obligationId)
        .map(Installments::details);
  }

  private static InstallmentDetails details(com.finances.installments.domain.Installment item) {
    return new InstallmentDetails(item.id(), item.obligationId(), item.amount());
  }
}
