package com.finances.obligation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.finance.api.OperationLookup;
import com.finances.obligation.api.ObligationPort;
import com.finances.obligation.domain.Obligation;
import com.finances.obligation.domain.ObligationDirection;
import com.finances.obligation.domain.ObligationException;
import com.finances.obligation.domain.ObligationRepository;
import com.finances.obligation.domain.ObligationStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ObligationsTest {

  private final ObligationRepository repository = mock(ObligationRepository.class);
  private final OperationLookup operationLookup = mock(OperationLookup.class);
  private final Obligations service = new Obligations(repository, operationLookup);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final LocalDate accrual = LocalDate.of(2026, 12, 1);
  private final LocalDate due = LocalDate.of(2026, 12, 20);

  @Test
  void createsReusesIdempotentRejectsMismatchAndCancels() {
    when(repository.save(any(Obligation.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    UUID originOperationId = UUID.randomUUID();
    when(operationLookup.exists(entityId, originOperationId)).thenReturn(true);

    var command =
        new Obligations.NewObligation(
            ObligationDirection.PAYABLE,
            "Energia",
            originOperationId,
            accrual,
            due,
            Money.brl("150.00"),
            "obl-1");

    Obligation created = service.create(entityId, command);
    assertThat(created.originalAmount()).isEqualTo(Money.brl("150.00"));
    assertThat(created.idempotencyKey()).isEqualTo("obl-1");

    when(repository.findByIdempotencyKey(entityId, "obl-1")).thenReturn(Optional.of(created));
    assertThat(service.create(entityId, command)).isSameAs(created);

    var mismatch =
        new Obligations.NewObligation(
            ObligationDirection.PAYABLE,
            "Outro valor",
            command.originOperationId(),
            accrual,
            due,
            Money.brl("150.00"),
            "obl-1");
    assertThatThrownBy(() -> service.create(entityId, mismatch))
        .isInstanceOf(ObligationException.class);

    when(repository.findById(entityId, created.id())).thenReturn(Optional.of(created));
    assertThat(service.find(entityId, created.id())).contains(created);

    Obligation cancelled = service.cancel(entityId, created.id(), "Duplicada");
    assertThat(cancelled.statusAt(due)).isEqualTo(ObligationStatus.CANCELLED);

    assertThatThrownBy(() -> service.cancel(entityId, UUID.randomUUID(), "Inexistente"))
        .isInstanceOf(ObligationException.class);
  }

  @Test
  void rejectsOriginOperationFromAnotherEntityOrMissingOperation() {
    UUID unknownOperation = UUID.randomUUID();
    var command =
        new Obligations.NewObligation(
            ObligationDirection.PAYABLE,
            "Compra",
            unknownOperation,
            accrual,
            due,
            Money.brl("150.00"),
            "missing-origin");

    assertThatThrownBy(() -> service.create(entityId, command))
        .isInstanceOf(ObligationException.class);
  }

  @Test
  void exposesLockedSettlementContextAndRecordsPartialSettlement() {
    UUID id = UUID.randomUUID();
    Obligation open =
        Obligation.create(
            new Obligation.Metadata(
                id, entityId, ObligationDirection.PAYABLE, "Aluguel", null, accrual, due),
            Money.brl("100.00"),
            "settle-me");
    when(repository.findByIdForUpdate(entityId, id)).thenReturn(Optional.of(open));
    when(repository.save(any(Obligation.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ObligationPort.SettlementContext context = service.settlementContext(entityId, id);
    service.recordSettlement(entityId, id, Money.brl("25.00"), LocalDate.of(2026, 12, 10));

    assertThat(context.direction()).isEqualTo(ObligationPort.Direction.PAYABLE);
    assertThat(context.pendingBalance()).isEqualTo(Money.brl("100.00"));
    ArgumentCaptor<Obligation> updated = ArgumentCaptor.forClass(Obligation.class);
    org.mockito.Mockito.verify(repository).save(updated.capture());
    assertThat(updated.getValue().settledAmount()).isEqualTo(Money.brl("25.00"));
    assertThat(updated.getValue().pendingBalance()).isEqualTo(Money.brl("75.00"));
  }

  @Test
  void exposesLockedAdjustmentContextAndPreservesOriginalAmount() {
    UUID id = UUID.randomUUID();
    Obligation open =
        Obligation.create(
            new Obligation.Metadata(
                id, entityId, ObligationDirection.PAYABLE, "Aluguel", null, accrual, due),
            Money.brl("100.00"),
            "adjust-me");
    when(repository.findByIdForUpdate(entityId, id)).thenReturn(Optional.of(open));
    when(repository.save(any(Obligation.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ObligationPort.AdjustmentContext context = service.adjustmentContext(entityId, id);
    service.recordAdjustment(entityId, id, Money.brl("15.00"));

    assertThat(context.totalAmount()).isEqualTo(Money.brl("100.00"));
    ArgumentCaptor<Obligation> updated = ArgumentCaptor.forClass(Obligation.class);
    org.mockito.Mockito.verify(repository).save(updated.capture());
    assertThat(updated.getValue().originalAmount()).isEqualTo(Money.brl("100.00"));
    assertThat(updated.getValue().adjustmentAmount()).isEqualTo(Money.brl("15.00"));
    assertThat(updated.getValue().currentTotal()).isEqualTo(Money.brl("115.00"));
  }

  @Test
  void checksForUncancelledObligationsBeforeOperationReversal() {
    UUID operationId = UUID.randomUUID();
    when(repository.hasUncancelledByOriginOperation(entityId, operationId)).thenReturn(true);

    assertThat(service.hasUncancelledByOriginOperation(entityId, operationId)).isTrue();
    when(repository.hasUncancelledByOriginOperation(entityId, operationId)).thenReturn(false);
    assertThat(service.hasUncancelledByOriginOperation(entityId, operationId)).isFalse();
  }

  @Test
  void doesNotCreateObligationsFromAnOperationWhoseJournalWasReversed() {
    UUID operationId = UUID.randomUUID();
    var command =
        new Obligations.NewObligation(
            ObligationDirection.PAYABLE,
            "Compra revertida",
            operationId,
            accrual,
            due,
            Money.brl("50.00"),
            "reversed-operation-source");

    assertThatThrownBy(() -> service.create(entityId, command))
        .isInstanceOf(ObligationException.class)
        .hasMessageContaining("origin operation");
  }

  @Test
  void createsInstallmentObligationsIdempotentlyAndRejectsInvalidReferences() {
    UUID id = UUID.randomUUID();
    UUID operationId = UUID.randomUUID();
    var request =
        new com.finances.obligation.api.ObligationPort.NewObligation(
            id,
            com.finances.obligation.api.ObligationPort.Direction.PAYABLE,
            "Parcela 1",
            operationId,
            accrual,
            due,
            Money.brl("50.00"),
            "installment-1");
    when(operationLookup.exists(entityId, operationId)).thenReturn(true);
    when(repository.save(any(Obligation.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    assertThat(service.create(entityId, request)).isEqualTo(id);
    Obligation created =
        Obligation.create(
            new Obligation.Metadata(
                id, entityId, ObligationDirection.PAYABLE, "Parcela 1", operationId, accrual, due),
            Money.brl("50.00"),
            "installment-1");
    when(repository.findByIdempotencyKey(entityId, "installment-1"))
        .thenReturn(Optional.of(created));
    assertThat(service.create(entityId, request)).isEqualTo(id);

    var changed =
        new com.finances.obligation.api.ObligationPort.NewObligation(
            UUID.randomUUID(),
            request.direction(),
            request.description(),
            request.originOperationId(),
            request.accrualDate(),
            request.dueDate(),
            Money.brl("51.00"),
            request.idempotencyKey());
    assertThatThrownBy(() -> service.create(entityId, changed))
        .isInstanceOf(ObligationException.class);

    UUID unknownOperation = UUID.randomUUID();
    var missingOrigin =
        new com.finances.obligation.api.ObligationPort.NewObligation(
            UUID.randomUUID(),
            request.direction(),
            request.description(),
            unknownOperation,
            request.accrualDate(),
            request.dueDate(),
            request.amount(),
            "missing-operation");
    assertThatThrownBy(() -> service.create(entityId, missingOrigin))
        .isInstanceOf(ObligationException.class);

    UUID duplicateId = UUID.randomUUID();
    when(repository.findById(entityId, duplicateId)).thenReturn(Optional.of(created));
    var duplicate =
        new com.finances.obligation.api.ObligationPort.NewObligation(
            duplicateId,
            request.direction(),
            request.description(),
            null,
            request.accrualDate(),
            request.dueDate(),
            request.amount(),
            "new-key");
    assertThatThrownBy(() -> service.create(entityId, duplicate))
        .isInstanceOf(ObligationException.class);
  }

  @Test
  void filtersByDuePeriodDirectionAndDerivedStatus() {
    LocalDate from = LocalDate.of(2026, 12, 1);
    LocalDate to = LocalDate.of(2026, 12, 31);
    Obligation payable =
        Obligation.create(
            new Obligation.Metadata(
                UUID.randomUUID(),
                entityId,
                ObligationDirection.PAYABLE,
                "Internet",
                null,
                accrual,
                LocalDate.of(2026, 12, 10)),
            Money.brl("100.00"),
            "p1");
    Obligation receivable =
        Obligation.create(
            new Obligation.Metadata(
                UUID.randomUUID(),
                entityId,
                ObligationDirection.RECEIVABLE,
                "Cliente",
                null,
                accrual,
                LocalDate.of(2026, 12, 25)),
            Money.brl("300.00"),
            "r1");

    when(repository.findByDuePeriod(entityId, from, to)).thenReturn(List.of(payable, receivable));

    LocalDate ref = LocalDate.of(2026, 12, 15);
    assertThat(
            service.listByDuePeriod(
                entityId, new Obligations.DuePeriodQuery(from, to, null, null, ref)))
        .containsExactly(payable, receivable);
    assertThat(
            service.listByDuePeriod(
                entityId,
                new Obligations.DuePeriodQuery(from, to, ObligationDirection.PAYABLE, null, ref)))
        .containsExactly(payable);
    assertThat(
            service.listByDuePeriod(
                entityId,
                new Obligations.DuePeriodQuery(from, to, null, ObligationStatus.OVERDUE, ref)))
        .containsExactly(payable);

    assertThatThrownBy(
            () ->
                service.listByDuePeriod(
                    entityId, new Obligations.DuePeriodQuery(to, from, null, null, ref)))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                service.listByDuePeriod(
                    entityId, new Obligations.DuePeriodQuery(null, to, null, null, ref)))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                service.listByDuePeriod(
                    entityId, new Obligations.DuePeriodQuery(from, null, null, null, ref)))
        .isInstanceOf(ObligationException.class);
    assertThatThrownBy(
            () ->
                service.listByDuePeriod(
                    entityId,
                    new Obligations.DuePeriodQuery(from, to, null, ObligationStatus.OVERDUE, null)))
        .isInstanceOf(ObligationException.class);
  }
}
