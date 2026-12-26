package com.finances.account.domain.model;

import java.time.OffsetDateTime;
import java.util.Objects;

public final class Account {

  private final Long id;
  private final Long ownerId;
  private Bank bank;
  private final OffsetDateTime creationDate;
  private OffsetDateTime dateUpdate;

  private Account(
      Long id, Long ownerId, Bank bank, OffsetDateTime creationDate, OffsetDateTime dateUpdate) {
    this.id = id;
    this.ownerId = Objects.requireNonNull(ownerId, "ID do titular da conta é obrigatório.");
    this.bank = Objects.requireNonNull(bank, "Banco da conta é obrigatório.");
    this.creationDate = creationDate;
    this.dateUpdate = dateUpdate;
  }

  public static Account open(Long ownerId, Bank bank) {
    return new Account(null, ownerId, bank, null, null);
  }

  public static Account reconstitute(
      Long id, Long ownerId, Bank bank, OffsetDateTime creationDate, OffsetDateTime dateUpdate) {
    Objects.requireNonNull(id, "ID da conta é obrigatório.");
    return new Account(id, ownerId, bank, creationDate, dateUpdate);
  }

  public void changeBank(Bank newBank) {
    this.bank = Objects.requireNonNull(newBank, "Banco da conta é obrigatório.");
    this.dateUpdate = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public Long getOwnerId() {
    return ownerId;
  }

  public Bank getBank() {
    return bank;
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
    if (!(other instanceof Account account)) {
      return false;
    }
    return id != null && Objects.equals(id, account.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
