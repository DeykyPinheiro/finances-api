package com.finances.transaction.domain.model;

import com.finances.transaction.domain.valueobject.Money;
import java.time.OffsetDateTime;
import java.util.Objects;

public final class Transaction {

  private final Long id;
  private final Long accountId;
  private final TransactionType type;
  private final Money money;
  private final String description;
  private final OffsetDateTime creationDate;
  private final OffsetDateTime dateUpdate;

  private Transaction(
      Long id,
      Long accountId,
      TransactionType type,
      Money money,
      String description,
      OffsetDateTime creationDate,
      OffsetDateTime dateUpdate) {
    this.id = id;
    this.accountId = Objects.requireNonNull(accountId, "ID da conta é obrigatório.");
    this.type = Objects.requireNonNull(type, "Tipo da transação é obrigatório.");
    this.money = Objects.requireNonNull(money, "Valor da transação é obrigatório.");
    this.description = description;
    this.creationDate = creationDate;
    this.dateUpdate = dateUpdate;
  }

  public static Transaction record(
      Long accountId, TransactionType type, Money money, String description) {
    return new Transaction(null, accountId, type, money, description, null, null);
  }

  public static Transaction reconstitute(
      Long id,
      Long accountId,
      TransactionType type,
      Money money,
      String description,
      OffsetDateTime creationDate,
      OffsetDateTime dateUpdate) {
    Objects.requireNonNull(id, "ID da transação é obrigatório.");
    return new Transaction(id, accountId, type, money, description, creationDate, dateUpdate);
  }

  public Long getId() {
    return id;
  }

  public Long getAccountId() {
    return accountId;
  }

  public TransactionType getType() {
    return type;
  }

  public Money getMoney() {
    return money;
  }

  public String getDescription() {
    return description;
  }

  public OffsetDateTime getCreationDate() {
    return creationDate;
  }

  public OffsetDateTime getDateUpdate() {
    return dateUpdate;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof Transaction transaction)) {
      return false;
    }
    return id != null && Objects.equals(id, transaction.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
