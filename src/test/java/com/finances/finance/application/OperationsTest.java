package com.finances.finance.application;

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
import com.finances.finance.api.OperationLookup;
import com.finances.finance.domain.Operation;
import com.finances.finance.domain.OperationRepository;
import com.finances.finance.domain.OperationType;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperationsTest {

  private final AccountingPort accounting = mock(AccountingPort.class);
  private final OperationRepository repository = mock(OperationRepository.class);
  private final Operations operations = new Operations(accounting, repository);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void unknownAccountsProduceNoEntry() {
    var command =
        new Operations.NewOperation(
            OperationType.TRANSFER,
            LocalDate.of(2026, 12, 29),
            "Transferência",
            Money.brl("10.00"),
            UUID.randomUUID(),
            UUID.randomUUID(),
            "k1");

    assertThatThrownBy(() -> operations.register(entityId, command))
        .isInstanceOf(IllegalArgumentException.class);
    verify(accounting, never()).postEntry(any(), any());
  }

  @Test
  void sameSourceAndDestinationAreRejected() {
    UUID accountId = UUID.randomUUID();
    var command =
        new Operations.NewOperation(
            OperationType.TRANSFER,
            LocalDate.of(2026, 12, 29),
            "Mesma conta",
            Money.brl("10.00"),
            accountId,
            accountId,
            "k1");

    assertThatThrownBy(() -> operations.register(entityId, command))
        .isInstanceOf(IllegalArgumentException.class);
    verify(accounting, never()).postEntry(any(), any());
  }

  @Test
  void registersReusesIdempotentAndRejectsTypeMismatch() {
    UUID revenueId = UUID.randomUUID();
    UUID assetId = UUID.randomUUID();
    UUID entryId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2026, 12, 29);

    when(accounting.accountCategories(entityId))
        .thenReturn(Map.of(revenueId, AccountCategory.REVENUE, assetId, AccountCategory.ASSET));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class))).thenReturn(entryId);

    var command =
        new Operations.NewOperation(
            OperationType.INCOME, date, "Salário", Money.brl("500.00"), revenueId, assetId, "k1");

    Operation created = operations.register(entityId, command);
    assertThat(created.journalEntryId()).isEqualTo(entryId);
    verify(repository).add(created);

    when(repository.findByJournalEntry(entityId, entryId)).thenReturn(Optional.of(created));
    assertThat(operations.register(entityId, command)).isSameAs(created);

    when(accounting.accountCategories(entityId))
        .thenReturn(Map.of(revenueId, AccountCategory.ASSET, assetId, AccountCategory.ASSET));
    var mismatched =
        new Operations.NewOperation(
            OperationType.TRANSFER, date, "Salário", Money.brl("500.00"), revenueId, assetId, "k1");
    assertThatThrownBy(() -> operations.register(entityId, mismatched))
        .isInstanceOf(IllegalArgumentException.class);

    when(repository.findById(entityId, created.id())).thenReturn(Optional.of(created));
    assertThat(operations.find(entityId, created.id())).contains(created);
    assertThat(operations.findOperation(entityId, created.id()))
        .contains(
            new OperationLookup.OperationDetails(created.id(), created.journalEntryId(), false));
    when(repository.findByIdForUpdate(entityId, created.id())).thenReturn(Optional.of(created));
    assertThat(operations.exists(entityId, created.id())).isTrue();
    when(accounting.isEntryReversed(entityId, created.journalEntryId())).thenReturn(true);
    assertThat(operations.exists(entityId, created.id())).isFalse();
  }

  @Test
  void validatesOperationTypeAccounts() {
    assertThat(OperationType.INCOME.accepts(AccountCategory.ASSET, AccountCategory.ASSET))
        .isFalse();
    assertThat(OperationType.INCOME.accepts(AccountCategory.REVENUE, AccountCategory.EXPENSE))
        .isFalse();
    assertThat(OperationType.PURCHASE.accepts(AccountCategory.LIABILITY, AccountCategory.EXPENSE))
        .isTrue();
  }
}
