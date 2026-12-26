package com.finances.transaction.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataTransactionJpaRepository
    extends JpaRepository<TransactionJpaEntity, Long> {}
