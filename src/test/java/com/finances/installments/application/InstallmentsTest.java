package com.finances.installments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.installments.domain.Installment;
import com.finances.installments.domain.InstallmentPlanRepository;
import com.finances.installments.domain.InstallmentType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InstallmentsTest {

  private final InstallmentPlanRepository repository = mock(InstallmentPlanRepository.class);
  private final Installments service = new Installments(repository);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final UUID obligationId = UUID.randomUUID();
  private final UUID installmentId = UUID.randomUUID();

  @Test
  void exposesInstallmentDetailsByIdAndObligation() {
    Installment installment =
        new Installment(
            installmentId,
            1,
            InstallmentType.REGULAR,
            LocalDate.of(2027, 1, 10),
            Money.brl("80.00"),
            Money.brl("5.00"),
            obligationId);
    when(repository.findInstallment(entityId, installmentId)).thenReturn(Optional.of(installment));
    when(repository.findInstallmentByObligation(entityId, obligationId))
        .thenReturn(Optional.of(installment));

    assertThat(service.findById(entityId, installmentId))
        .hasValueSatisfying(
            details -> {
              assertThat(details.obligationId()).isEqualTo(obligationId);
              assertThat(details.amount()).isEqualTo(Money.brl("85.00"));
            });
    assertThat(service.findByObligationId(entityId, obligationId))
        .hasValueSatisfying(details -> assertThat(details.id()).isEqualTo(installmentId));
  }
}
