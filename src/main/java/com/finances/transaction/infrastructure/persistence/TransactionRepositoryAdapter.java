package com.finances.transaction.infrastructure.persistence;

import com.finances.Money;
import com.finances.transaction.domain.model.Transaction;
import com.finances.transaction.domain.port.TransactionRepository;
import java.util.Currency;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class TransactionRepositoryAdapter implements TransactionRepository {

  private final SpringDataTransactionJpaRepository jpaRepository;

  public TransactionRepositoryAdapter(SpringDataTransactionJpaRepository jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  public Transaction save(Transaction transaction) {
    TransactionJpaEntity entity = new TransactionJpaEntity();
    entity.setId(transaction.getId());
    entity.setAccountId(transaction.getAccountId());
    entity.setTransactionType(transaction.getType());
    entity.setAmount(transaction.getMoney().amount());
    entity.setDescription(transaction.getDescription());
    entity.setCreationDate(transaction.getCreationDate());
    entity.setDateUpdate(transaction.getDateUpdate());
    return toDomain(jpaRepository.save(entity));
  }

  @Override
  public Optional<Transaction> findById(Long id) {
    return jpaRepository.findById(id).map(TransactionRepositoryAdapter::toDomain);
  }

  private static Transaction toDomain(TransactionJpaEntity entity) {
    return Transaction.reconstitute(
        entity.getId(),
        entity.getAccountId(),
        entity.getTransactionType(),
        new Money(entity.getAmount(), Currency.getInstance("BRL")),
        entity.getDescription(),
        entity.getCreationDate(),
        entity.getDateUpdate());
  }
}
