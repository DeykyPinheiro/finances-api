package com.finances.transaction.domain.port;

import com.finances.transaction.domain.model.Transaction;
import java.util.Optional;

public interface TransactionRepository {

  Transaction save(Transaction transaction);

  Optional<Transaction> findById(Long id);
}
