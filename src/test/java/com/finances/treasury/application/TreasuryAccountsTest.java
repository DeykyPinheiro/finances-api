package com.finances.treasury.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import com.finances.treasury.domain.TreasuryException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TreasuryAccountsTest {

  private final TreasuryAccountRepository repository = mock(TreasuryAccountRepository.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final TreasuryAccounts service = new TreasuryAccounts(repository, accounting);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void registersCashAndCardAgainstTheirAccountingCategories() {
    UUID cashId = UUID.randomUUID();
    UUID cardId = UUID.randomUUID();
    when(accounting.accountCategories(entityId))
        .thenReturn(Map.of(cashId, AccountCategory.ASSET, cardId, AccountCategory.LIABILITY));
    when(repository.findByAccountId(entityId, cashId)).thenReturn(Optional.empty());
    when(repository.findByAccountId(entityId, cardId)).thenReturn(Optional.empty());
    when(repository.add(org.mockito.ArgumentMatchers.any(TreasuryAccount.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    assertThat(service.register(entityId, cashId, TreasuryAccountKind.BANK).kind())
        .isEqualTo(TreasuryAccountKind.BANK);
    assertThat(service.register(entityId, cardId, TreasuryAccountKind.CREDIT_CARD).kind())
        .isEqualTo(TreasuryAccountKind.CREDIT_CARD);
  }

  @Test
  void rejectsWrongCategoryAndDuplicateClassification() {
    UUID accountId = UUID.randomUUID();
    when(accounting.accountCategories(entityId))
        .thenReturn(Map.of(accountId, AccountCategory.LIABILITY));
    assertThatThrownBy(() -> service.register(entityId, accountId, TreasuryAccountKind.BANK))
        .isInstanceOf(TreasuryException.class);
    when(accounting.accountCategories(entityId))
        .thenReturn(Map.of(accountId, AccountCategory.ASSET));
    when(repository.findByAccountId(entityId, accountId))
        .thenReturn(
            Optional.of(
                new TreasuryAccount(
                    UUID.randomUUID(), entityId, accountId, TreasuryAccountKind.CASH, true)));
    assertThatThrownBy(() -> service.register(entityId, accountId, TreasuryAccountKind.BANK))
        .isInstanceOf(TreasuryException.class);
  }
}
