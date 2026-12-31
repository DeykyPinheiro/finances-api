package com.finances.settlements.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.api.EntrySide;
import com.finances.installments.api.InstallmentPort;
import com.finances.obligation.api.ObligationPort;
import com.finances.settlements.domain.Settlement;
import com.finances.settlements.domain.SettlementException;
import com.finances.settlements.domain.SettlementRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementsTest {

  private final SettlementRepository repository = mock(SettlementRepository.class);
  private final ObligationPort obligations = mock(ObligationPort.class);
  private final InstallmentPort installments = mock(InstallmentPort.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final Settlements service =
      new Settlements(repository, obligations, installments, accounting);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final UUID cashAccountId = UUID.randomUUID();
  private final UUID liabilityAccountId = UUID.randomUUID();
  private final UUID receivableAccountId = UUID.randomUUID();
  private final UUID obligationId = UUID.randomUUID();
  private final UUID journalEntryId = UUID.randomUUID();
  private final LocalDate date = LocalDate.of(2027, 1, 10);

  private Settlements.NewSettlement payable(Money amount) {
    return new Settlements.NewSettlement(
        date,
        cashAccountId,
        amount,
        List.of(new Settlement.AllocationRequest(obligationId, null, liabilityAccountId, amount)),
        "pay-1");
  }

  private void allowAccounts() {
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                cashAccountId, AccountCategory.ASSET,
                liabilityAccountId, AccountCategory.LIABILITY,
                receivableAccountId, AccountCategory.ASSET));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class))).thenReturn(journalEntryId);
  }

  @Test
  void recordsPartialPayableAndPostsBalancedEntry() {
    Money payment = Money.brl("25.00");
    when(repository.findByIdempotencyKey(entityId, "pay-1")).thenReturn(Optional.empty());
    when(obligations.settlementContext(entityId, obligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.PAYABLE, Money.brl("100.00"), Money.brl("100.00")));
    allowAccounts();

    Settlement created = service.create(entityId, payable(payment));

    assertThat(created.direction()).isEqualTo(ObligationPort.Direction.PAYABLE);
    assertThat(created.amount()).isEqualTo(payment);
    assertThat(created.journalEntryId()).isEqualTo(journalEntryId);
    verify(obligations).recordSettlement(entityId, obligationId, payment, date);
    verify(repository).add(created);
    org.mockito.ArgumentCaptor<EntryRequest> entry =
        org.mockito.ArgumentCaptor.forClass(EntryRequest.class);
    verify(accounting).postEntry(eq(entityId), entry.capture());
    assertThat(entry.getValue().lines())
        .extracting(line -> line.accountId())
        .containsExactly(liabilityAccountId, cashAccountId);
    assertThat(entry.getValue().lines())
        .extracting(line -> line.side())
        .containsExactly(EntrySide.DEBIT, EntrySide.CREDIT);
  }

  @Test
  void allocatesOneReceiptAcrossMultipleReceivables() {
    UUID secondObligationId = UUID.randomUUID();
    UUID secondReceivableAccountId = UUID.randomUUID();
    Money total = Money.brl("100.00");
    var command =
        new Settlements.NewSettlement(
            date,
            cashAccountId,
            total,
            List.of(
                new Settlement.AllocationRequest(
                    obligationId, null, receivableAccountId, Money.brl("40.00")),
                new Settlement.AllocationRequest(
                    secondObligationId, null, secondReceivableAccountId, Money.brl("60.00"))),
            "receipt-1");
    when(repository.findByIdempotencyKey(entityId, "receipt-1")).thenReturn(Optional.empty());
    when(obligations.settlementContext(entityId, obligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.RECEIVABLE, Money.brl("40.00"), Money.brl("40.00")));
    when(obligations.settlementContext(entityId, secondObligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.RECEIVABLE, Money.brl("60.00"), Money.brl("60.00")));
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                cashAccountId, AccountCategory.ASSET,
                receivableAccountId, AccountCategory.ASSET,
                secondReceivableAccountId, AccountCategory.ASSET));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class))).thenReturn(journalEntryId);

    Settlement created = service.create(entityId, command);

    assertThat(created.allocations()).hasSize(2);
    verify(obligations).recordSettlement(entityId, obligationId, Money.brl("40.00"), date);
    verify(obligations).recordSettlement(entityId, secondObligationId, Money.brl("60.00"), date);
    org.mockito.ArgumentCaptor<EntryRequest> entry =
        org.mockito.ArgumentCaptor.forClass(EntryRequest.class);
    verify(accounting).postEntry(eq(entityId), entry.capture());
    assertThat(entry.getValue().lines())
        .extracting(line -> line.side())
        .containsExactly(EntrySide.DEBIT, EntrySide.CREDIT, EntrySide.CREDIT);
  }

  @Test
  void rejectsMixedDirectionsAndOverpaymentBeforePosting() {
    UUID secondObligationId = UUID.randomUUID();
    var mixed =
        new Settlements.NewSettlement(
            date,
            cashAccountId,
            Money.brl("50.00"),
            List.of(
                new Settlement.AllocationRequest(
                    obligationId, null, liabilityAccountId, Money.brl("25.00")),
                new Settlement.AllocationRequest(
                    secondObligationId, null, receivableAccountId, Money.brl("25.00"))),
            "mixed");
    when(repository.findByIdempotencyKey(entityId, "mixed")).thenReturn(Optional.empty());
    when(obligations.settlementContext(entityId, obligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.PAYABLE, Money.brl("25.00"), Money.brl("25.00")));
    when(obligations.settlementContext(entityId, secondObligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.RECEIVABLE, Money.brl("25.00"), Money.brl("25.00")));

    assertThatThrownBy(() -> service.create(entityId, mixed))
        .isInstanceOf(SettlementException.class);
    verify(accounting, never()).postEntry(eq(entityId), any());

    when(repository.findByIdempotencyKey(entityId, "pay-1")).thenReturn(Optional.empty());
    when(obligations.settlementContext(entityId, obligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.PAYABLE, Money.brl("100.00"), Money.brl("10.00")));
    assertThatThrownBy(() -> service.create(entityId, payable(Money.brl("20.00"))))
        .isInstanceOf(SettlementException.class);
    verify(accounting, never()).postEntry(eq(entityId), any());
  }

  @Test
  void installmentAllocationMustMatchItsObligation() {
    UUID installmentId = UUID.randomUUID();
    var command =
        new Settlements.NewSettlement(
            date,
            cashAccountId,
            Money.brl("10.00"),
            List.of(
                new Settlement.AllocationRequest(
                    obligationId, installmentId, liabilityAccountId, Money.brl("10.00"))),
            "installment-payment");
    when(repository.findByIdempotencyKey(entityId, "installment-payment"))
        .thenReturn(Optional.empty());
    when(obligations.settlementContext(entityId, obligationId))
        .thenReturn(
            new ObligationPort.SettlementContext(
                ObligationPort.Direction.PAYABLE, Money.brl("10.00"), Money.brl("10.00")));
    when(installments.findById(entityId, installmentId))
        .thenReturn(
            Optional.of(
                new InstallmentPort.InstallmentDetails(
                    installmentId, UUID.randomUUID(), Money.brl("10.00"))));

    assertThatThrownBy(() -> service.create(entityId, command))
        .isInstanceOf(SettlementException.class);
    verify(accounting, never()).postEntry(eq(entityId), any());
  }

  @Test
  void reusesIdempotentSettlementWithoutRepeatingEffects() {
    Money payment = Money.brl("25.00");
    var command = payable(payment);
    Settlement existing =
        Settlement.create(
            entityId,
            ObligationPort.Direction.PAYABLE,
            new Settlement.Terms(date, cashAccountId, payment, journalEntryId, "pay-1"),
            command.allocations());
    when(repository.findByIdempotencyKey(entityId, "pay-1")).thenReturn(Optional.of(existing));

    assertThat(service.create(entityId, command)).isSameAs(existing);
    verify(accounting, never()).postEntry(eq(entityId), any());
    verify(obligations, never()).recordSettlement(eq(entityId), any(), any(), any());
  }
}
