package com.finances.accounting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.Nature;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChartOfAccountsTest {

  private final AccountRepository repository = mock(AccountRepository.class);
  private final ChartOfAccounts chart = new ChartOfAccounts(repository);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void createsAccountsWithDefaultAndExplicitNature() {
    when(repository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Account root =
        chart.create(
            entityId,
            new ChartOfAccounts.NewAccount(null, "1", "Ativo", AccountType.ASSET, null, false));
    assertThat(root.nature()).isEqualTo(Nature.DEBIT);
    verify(repository).save(root);

    when(repository.findAll(entityId)).thenReturn(List.of(root));
    Account child =
        chart.create(
            entityId,
            new ChartOfAccounts.NewAccount(
                root.id(), "1.1", "Redutora", AccountType.ASSET, Nature.CREDIT, true));
    assertThat(child.nature()).isEqualTo(Nature.CREDIT);

    assertThatThrownBy(
            () ->
                chart.create(
                    entityId,
                    new ChartOfAccounts.NewAccount(
                        null, "1", "Duplicada", AccountType.ASSET, null, false)))
        .isInstanceOf(AccountingException.class);
  }

  @Test
  void movesRenamesDeactivatesAndBuildsTree() {
    Account rootA =
        new Account(
            UUID.randomUUID(),
            entityId,
            null,
            "1",
            "Ativo",
            AccountType.ASSET,
            Nature.DEBIT,
            false,
            true);
    Account rootB =
        new Account(
            UUID.randomUUID(),
            entityId,
            null,
            "2",
            "Ativo 2",
            AccountType.ASSET,
            Nature.DEBIT,
            false,
            true);
    Account child =
        new Account(
            UUID.randomUUID(),
            entityId,
            rootA.id(),
            "1.1",
            "Caixa",
            AccountType.ASSET,
            Nature.DEBIT,
            true,
            true);
    when(repository.findAll(entityId)).thenReturn(List.of(rootB, child, rootA));

    List<ChartOfAccounts.Node> tree = chart.tree(entityId);
    assertThat(tree).hasSize(2);
    assertThat(tree.get(0).account().code()).isEqualTo("1");
    assertThat(tree.get(0).children()).hasSize(1);

    chart.move(entityId, child.id(), rootB.id());
    chart.move(entityId, child.id(), null);
    chart.rename(entityId, child.id(), "Banco");
    chart.deactivate(entityId, child.id());

    assertThatThrownBy(() -> chart.move(entityId, rootA.id(), child.id()))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> chart.deactivate(entityId, rootA.id()))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> chart.rename(entityId, UUID.randomUUID(), "X"))
        .isInstanceOf(AccountingException.class);
    verify(repository, times(4)).save(any(Account.class));
  }

  @Test
  void returnsAncestorsAndDescendants() {
    Account root =
        new Account(
            UUID.randomUUID(),
            entityId,
            null,
            "1",
            "Ativo",
            AccountType.ASSET,
            Nature.DEBIT,
            false,
            true);
    Account group =
        new Account(
            UUID.randomUUID(),
            entityId,
            root.id(),
            "1.1",
            "Circulante",
            AccountType.ASSET,
            Nature.DEBIT,
            false,
            true);
    Account leaf =
        new Account(
            UUID.randomUUID(),
            entityId,
            group.id(),
            "1.1.1",
            "Caixa",
            AccountType.ASSET,
            Nature.DEBIT,
            true,
            true);
    when(repository.findAll(entityId)).thenReturn(List.of(leaf, root, group));

    assertThat(chart.ancestors(entityId, leaf.id())).containsExactly(group, root);
    assertThat(chart.ancestors(entityId, root.id())).isEmpty();
    assertThat(chart.descendants(entityId, root.id())).containsExactly(group, leaf);
    assertThat(chart.descendants(entityId, leaf.id())).isEmpty();
    assertThatThrownBy(() -> chart.ancestors(entityId, UUID.randomUUID()))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> chart.descendants(entityId, UUID.randomUUID()))
        .isInstanceOf(AccountingException.class);
  }
}
