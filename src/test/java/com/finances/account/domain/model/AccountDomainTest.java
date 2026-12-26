package com.finances.account.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class AccountDomainTest {

  @Test
  void shouldOpenChangeBankAndCompareById() {
    Account account = Account.open(10L, Bank.BRADESCO);
    assertEquals(10L, account.getOwnerId());
    assertEquals(Bank.BRADESCO, account.getBank());

    account.changeBank(Bank.SANTANDER);
    assertEquals(Bank.SANTANDER, account.getBank());
    assertNotNull(account.getDateUpdate());

    Account a1 = Account.reconstitute(1L, 10L, Bank.BRADESCO, null, null);
    Account a2 = Account.reconstitute(1L, 10L, Bank.SANTANDER, null, null);
    assertEquals(a1, a1);
    assertEquals(a1, a2);
    assertEquals(a1.hashCode(), a2.hashCode());
    assertNotEquals(account, a1);
    assertNotEquals(a1, "x");
  }

  @Test
  void shouldRejectInvalidAccountState() {
    assertThrows(NullPointerException.class, () -> Account.open(null, Bank.BRADESCO));
    assertThrows(NullPointerException.class, () -> Account.open(1L, null));
    assertThrows(
        NullPointerException.class,
        () -> Account.reconstitute(null, 1L, Bank.BRADESCO, null, null));
  }
}
