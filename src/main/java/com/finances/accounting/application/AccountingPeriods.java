package com.finances.accounting.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.AccountingPeriod;
import com.finances.accounting.domain.AccountingPeriodRepository;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccountingPeriods {

  private final AccountRepository accounts;
  private final AccountingPeriodRepository periods;

  public AccountingPeriods(AccountRepository accounts, AccountingPeriodRepository periods) {
    this.accounts = accounts;
    this.periods = periods;
  }

  public AccountingPeriod close(FinancialEntityId entityId, YearMonth period, String reason) {
    accounts.lockChart(entityId);
    Instant now = Instant.now();
    AccountingPeriod next =
        periods
            .find(entityId, period)
            .map(existing -> existing.close(now, reason))
            .orElseGet(() -> AccountingPeriod.closed(entityId, period, now, reason));
    return periods.save(next);
  }

  public AccountingPeriod reopen(FinancialEntityId entityId, YearMonth period, String reason) {
    accounts.lockChart(entityId);
    AccountingPeriod existing =
        periods
            .find(entityId, period)
            .orElseThrow(() -> new AccountingException("Failed to find accounting period"));
    return periods.save(existing.reopen(Instant.now(), reason));
  }

  @Transactional(readOnly = true)
  public List<AccountingPeriod> list(FinancialEntityId entityId) {
    return periods.findAll(entityId);
  }
}
