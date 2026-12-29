package com.finances.accounting.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.Nature;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ChartOfAccounts {

  public record NewAccount(
      UUID parentId,
      String code,
      String name,
      AccountType type,
      Nature nature,
      boolean analytical) {}

  public record Node(Account account, List<Node> children) {
    public Node {
      children = List.copyOf(children);
    }
  }

  private final AccountRepository repository;

  public ChartOfAccounts(AccountRepository repository) {
    this.repository = repository;
  }

  public Account create(FinancialEntityId entityId, NewAccount command) {
    Map<UUID, Account> accounts = lockAndLoad(entityId);
    if (accounts.values().stream().anyMatch(a -> a.code().equals(command.code()))) {
      throw new AccountingException("Failed to create account with duplicated code");
    }
    if (command.parentId() != null) {
      require(accounts, command.parentId()).ensureCanHaveChild(command.type());
    }
    Nature nature = command.nature() != null ? command.nature() : command.type().defaultNature();
    Account account =
        new Account(
            UUID.randomUUID(),
            entityId,
            command.parentId(),
            command.code(),
            command.name(),
            command.type(),
            nature,
            command.analytical(),
            true);
    repository.save(account);
    return account;
  }

  public void move(FinancialEntityId entityId, UUID accountId, UUID newParentId) {
    Map<UUID, Account> accounts = lockAndLoad(entityId);
    Account account = require(accounts, accountId);
    if (newParentId != null) {
      require(accounts, newParentId).ensureCanHaveChild(account.type());
      for (UUID id = newParentId; id != null; id = require(accounts, id).parentId()) {
        if (id.equals(accountId)) {
          throw new AccountingException("Failed to move account because it creates a cycle");
        }
      }
    }
    repository.save(account.movedTo(newParentId));
  }

  public void rename(FinancialEntityId entityId, UUID accountId, String name) {
    repository.save(require(lockAndLoad(entityId), accountId).renamedTo(name));
  }

  public void deactivate(FinancialEntityId entityId, UUID accountId) {
    Map<UUID, Account> accounts = lockAndLoad(entityId);
    Account account = require(accounts, accountId);
    if (accounts.values().stream().anyMatch(a -> a.active() && accountId.equals(a.parentId()))) {
      throw new AccountingException("Failed to deactivate account with active children");
    }
    repository.save(account.deactivated());
  }

  @Transactional(readOnly = true)
  public List<Node> tree(FinancialEntityId entityId) {
    return childrenOf(null, repository.findAll(entityId));
  }

  private List<Node> childrenOf(UUID parentId, List<Account> all) {
    return all.stream()
        .filter(a -> Objects.equals(a.parentId(), parentId))
        .sorted(Comparator.comparing(Account::code))
        .map(a -> new Node(a, childrenOf(a.id(), all)))
        .toList();
  }

  private Map<UUID, Account> lockAndLoad(FinancialEntityId entityId) {
    repository.lockChart(entityId);
    return repository.findAll(entityId).stream()
        .collect(Collectors.toMap(Account::id, Function.identity()));
  }

  private Account require(Map<UUID, Account> accounts, UUID id) {
    Account account = accounts.get(id);
    if (account == null) {
      throw new AccountingException("Failed to find account");
    }
    return account;
  }
}
