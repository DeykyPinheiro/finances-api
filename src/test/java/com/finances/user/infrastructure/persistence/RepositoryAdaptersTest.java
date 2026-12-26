package com.finances.user.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finances.account.domain.model.Account;
import com.finances.account.domain.model.Bank;
import com.finances.account.infrastructure.persistence.AccountRepositoryAdapter;
import com.finances.account.infrastructure.persistence.SpringDataAccountJpaRepository;
import com.finances.shared.api.pagination.PageQuery;
import com.finances.transaction.domain.model.Transaction;
import com.finances.transaction.domain.model.TransactionType;
import com.finances.transaction.domain.valueobject.Money;
import com.finances.transaction.infrastructure.persistence.SpringDataTransactionJpaRepository;
import com.finances.transaction.infrastructure.persistence.TransactionRepositoryAdapter;
import com.finances.user.domain.model.User;
import com.finances.user.domain.valueobject.Email;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class RepositoryAdaptersTest {

  @Autowired private SpringDataUserJpaRepository userJpaRepository;
  @Autowired private SpringDataAccountJpaRepository accountJpaRepository;
  @Autowired private SpringDataTransactionJpaRepository transactionJpaRepository;

  @Test
  void shouldPersistAndRetrieveAcrossModulesById() {
    UserRepositoryAdapter userRepo = new UserRepositoryAdapter(userJpaRepository);
    User savedUser =
        userRepo.save(
            User.create("Deyky", new Email("repo@test.com"), "hash", LocalDate.of(1995, 1, 1)));
    assertTrue(userRepo.findById(savedUser.getId()).isPresent());
    assertTrue(userRepo.findByEmail(new Email("repo@test.com")).isPresent());
    assertEquals(1, userRepo.findAll(new PageQuery(0, 10)).content().size());

    AccountRepositoryAdapter accountRepo = new AccountRepositoryAdapter(accountJpaRepository);
    Account savedAccount = accountRepo.save(Account.open(savedUser.getId(), Bank.BRADESCO));
    assertTrue(accountRepo.findById(savedAccount.getId()).isPresent());

    TransactionRepositoryAdapter txRepo =
        new TransactionRepositoryAdapter(transactionJpaRepository);
    Transaction savedTx =
        txRepo.save(
            Transaction.record(
                savedAccount.getId(),
                TransactionType.INPUT,
                new Money(new BigDecimal("150.00")),
                "Depósito"));
    assertTrue(txRepo.findById(savedTx.getId()).isPresent());

    userRepo.delete(savedUser);
    assertTrue(userRepo.findById(savedUser.getId()).isEmpty());
  }
}
