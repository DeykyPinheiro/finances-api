package com.finances.installments.api;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.util.Optional;
import java.util.UUID;

/** Consulta parcelas para validar liquidações sem expor persistência do módulo. */
public interface InstallmentPort {

  record InstallmentDetails(UUID id, UUID obligationId, Money amount) {}

  Optional<InstallmentDetails> findById(FinancialEntityId entityId, UUID installmentId);

  Optional<InstallmentDetails> findByObligationId(FinancialEntityId entityId, UUID obligationId);
}
