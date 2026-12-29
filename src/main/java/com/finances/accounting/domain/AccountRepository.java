package com.finances.accounting.domain;

import com.finances.FinancialEntityId;

import java.util.List;

public interface AccountRepository {
    /** Serializa alterações estruturais da entidade até o fim da transação. */
    void lockChart(FinancialEntityId entityId);

    List<Account> findAll(FinancialEntityId entityId);

    void save(Account account);
}
