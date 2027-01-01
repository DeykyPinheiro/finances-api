package com.finances.reversals.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.accounting.api.AccountingPort;
import com.finances.finance.api.OperationLookup;
import com.finances.obligation.api.ObligationPort;
import com.finances.reversals.domain.OperationReversal;
import com.finances.reversals.domain.OperationReversalRepository;
import com.finances.reversals.domain.ReversalException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReversalsTest {

  private final OperationReversalRepository repository = mock(OperationReversalRepository.class);
  private final OperationLookup operations = mock(OperationLookup.class);
  private final ObligationPort obligations = mock(ObligationPort.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final Reversals service = new Reversals(repository, operations, obligations, accounting);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final UUID operationId = UUID.randomUUID();
  private final UUID originalEntryId = UUID.randomUUID();
  private final LocalDate date = LocalDate.of(2027, 1, 10);

  @Test
  void reversesTheOperationJournalEntryAndPersistsTheLink() {
    UUID reversalEntryId = UUID.randomUUID();
    when(operations.findOperationForUpdate(entityId, operationId))
        .thenReturn(
            Optional.of(new OperationLookup.OperationDetails(operationId, originalEntryId, false)));
    when(accounting.reverseEntry(
            eq(entityId),
            eq(originalEntryId),
            eq(date),
            org.mockito.ArgumentMatchers.anyString(),
            eq("REV:operation-reversal-1")))
        .thenReturn(reversalEntryId);
    var command =
        new Reversals.ReverseOperation(
            operationId, date, "Lançamento incorreto", "operation-reversal-1");

    OperationReversal reversal = service.reverse(entityId, command);

    assertThat(reversal.originalJournalEntryId()).isEqualTo(originalEntryId);
    assertThat(reversal.reversalJournalEntryId()).isEqualTo(reversalEntryId);
    assertThat(reversal.operationId()).isEqualTo(operationId);
    verify(repository).add(reversal);
  }

  @Test
  void replaysIdempotentReversalAndRejectsASecondKeyForSameOperation() {
    var command =
        new Reversals.ReverseOperation(
            operationId, date, "Lançamento incorreto", "operation-reversal-1");
    OperationReversal existing =
        new OperationReversal(
            UUID.randomUUID(),
            entityId,
            operationId,
            originalEntryId,
            UUID.randomUUID(),
            date,
            "Lançamento incorreto",
            "operation-reversal-1");
    when(repository.findByIdempotencyKey(entityId, "operation-reversal-1"))
        .thenReturn(Optional.of(existing));

    assertThat(service.reverse(entityId, command)).isSameAs(existing);
    verify(accounting, never())
        .reverseEntry(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString());

    when(repository.findByIdempotencyKey(entityId, "operation-reversal-2"))
        .thenReturn(Optional.empty());
    when(repository.findByOperationId(entityId, operationId)).thenReturn(Optional.of(existing));
    var secondKey =
        new Reversals.ReverseOperation(operationId, date, "Outro motivo", "operation-reversal-2");
    assertThatThrownBy(() -> service.reverse(entityId, secondKey))
        .isInstanceOf(ReversalException.class);
  }

  @Test
  void rejectsAnOperationOutsideTheEntity() {
    when(repository.findByIdempotencyKey(entityId, "missing")).thenReturn(Optional.empty());
    when(repository.findByOperationId(entityId, operationId)).thenReturn(Optional.empty());
    when(operations.findOperation(entityId, operationId)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Reversals.ReverseOperation(operationId, date, "Motivo", "missing")))
        .isInstanceOf(ReversalException.class);
    verify(accounting, never())
        .reverseEntry(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString());
  }

  @Test
  void refusesToReverseAnOperationWithAnUncancelledObligation() {
    when(repository.findByIdempotencyKey(entityId, "operation-reversal-3"))
        .thenReturn(Optional.empty());
    when(repository.findByOperationId(entityId, operationId)).thenReturn(Optional.empty());
    when(operations.findOperationForUpdate(entityId, operationId))
        .thenReturn(
            Optional.of(new OperationLookup.OperationDetails(operationId, originalEntryId, false)));
    when(obligations.hasUncancelledByOriginOperation(entityId, operationId)).thenReturn(true);

    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Reversals.ReverseOperation(
                        operationId, date, "Compra parcelada", "operation-reversal-3")))
        .isInstanceOf(ReversalException.class)
        .hasMessageContaining("uncancelled obligation");
    verify(accounting, never())
        .reverseEntry(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString());
  }

  @Test
  void refusesToPersistAReversalIfTheJournalEntryWasAlreadyReversed() {
    when(repository.findByIdempotencyKey(entityId, "operation-reversal-4"))
        .thenReturn(Optional.empty());
    when(repository.findByOperationId(entityId, operationId)).thenReturn(Optional.empty());
    when(operations.findOperationForUpdate(entityId, operationId))
        .thenReturn(
            Optional.of(new OperationLookup.OperationDetails(operationId, originalEntryId, true)));

    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Reversals.ReverseOperation(
                        operationId, date, "Já estornado", "operation-reversal-4")))
        .isInstanceOf(ReversalException.class)
        .hasMessageContaining("already reversed");
    verify(repository, never()).add(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void replaysAConcurrentOperationReversalAfterAcquiringTheOperationLock() {
    String key = "operation-reversal-race";
    var command = new Reversals.ReverseOperation(operationId, date, "Motivo", key);
    OperationReversal existing =
        new OperationReversal(
            UUID.randomUUID(),
            entityId,
            operationId,
            originalEntryId,
            UUID.randomUUID(),
            date,
            "Motivo",
            key);
    when(repository.findByIdempotencyKey(entityId, key))
        .thenReturn(Optional.empty(), Optional.of(existing));
    when(operations.findOperationForUpdate(entityId, operationId))
        .thenReturn(
            Optional.of(new OperationLookup.OperationDetails(operationId, originalEntryId, true)));

    assertThat(service.reverse(entityId, command)).isSameAs(existing);
    verify(accounting, never())
        .reverseEntry(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString());
  }

  @Test
  void rejectsInvalidOperationReversalFieldsAndMismatchedReplay() {
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId, new Reversals.ReverseOperation(null, date, "Motivo", "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId, new Reversals.ReverseOperation(operationId, null, "Motivo", "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId, new Reversals.ReverseOperation(operationId, date, " ", "key")))
        .isInstanceOf(ReversalException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Reversals.ReverseOperation(operationId, date, "Motivo", " ".repeat(97))))
        .isInstanceOf(ReversalException.class);

    var command = new Reversals.ReverseOperation(operationId, date, "Motivo", "reversal-mismatch");
    OperationReversal existing =
        new OperationReversal(
            UUID.randomUUID(),
            entityId,
            operationId,
            originalEntryId,
            UUID.randomUUID(),
            date,
            "Motivo",
            "reversal-mismatch");
    when(repository.findByIdempotencyKey(entityId, "reversal-mismatch"))
        .thenReturn(Optional.of(existing));
    var mismatched =
        new Reversals.ReverseOperation(
            operationId, date.plusDays(1), "Outro motivo", "reversal-mismatch");
    assertThatThrownBy(() -> service.reverse(entityId, mismatched))
        .isInstanceOf(ReversalException.class);
  }
}
