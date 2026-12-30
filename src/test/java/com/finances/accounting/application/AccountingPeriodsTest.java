package com.finances.accounting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.AccountingPeriod;
import com.finances.accounting.domain.AccountingPeriodRepository;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountingPeriodsTest {

  private final AccountRepository accounts = mock(AccountRepository.class);
  private final AccountingPeriodRepository repository = mock(AccountingPeriodRepository.class);
  private final AccountingPeriods service = new AccountingPeriods(accounts, repository);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final YearMonth december = YearMonth.of(2026, 12);

  @Test
  void closesReopensAndListsPeriods() {
    when(repository.save(any(AccountingPeriod.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    AccountingPeriod closed = service.close(entityId, december, "Fechamento");
    assertThat(closed.isClosed()).isTrue();
    assertThat(closed.period()).isEqualTo(december);
    verify(accounts).lockChart(entityId);

    when(repository.find(entityId, december)).thenReturn(Optional.of(closed));
    assertThatThrownBy(() -> service.close(entityId, december, "Duplicado"))
        .isInstanceOf(AccountingException.class);

    AccountingPeriod reopened = service.reopen(entityId, december, "Ajuste autorizado");
    assertThat(reopened.isClosed()).isFalse();
    assertThat(reopened.reason()).isEqualTo("Ajuste autorizado");

    when(repository.find(entityId, december)).thenReturn(Optional.of(reopened));
    assertThatThrownBy(() -> service.reopen(entityId, december, "Duplicado"))
        .isInstanceOf(AccountingException.class);

    AccountingPeriod closedAgain = service.close(entityId, december, "Novo fechamento");
    assertThat(closedAgain.isClosed()).isTrue();
    assertThat(closedAgain.id()).isEqualTo(closed.id());

    when(repository.findAll(entityId)).thenReturn(List.of(closedAgain));
    assertThat(service.list(entityId)).containsExactly(closedAgain);
  }

  @Test
  void validatesMissingPeriodAndInvalidReason() {
    assertThatThrownBy(() -> service.reopen(entityId, december, "Reabrir inexistente"))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> AccountingPeriod.closed(entityId, december, Instant.EPOCH, " "))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> AccountingPeriod.closed(entityId, december, Instant.EPOCH, null))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () -> AccountingPeriod.closed(entityId, december, Instant.EPOCH, "x".repeat(256)))
        .isInstanceOf(AccountingException.class);
  }
}
