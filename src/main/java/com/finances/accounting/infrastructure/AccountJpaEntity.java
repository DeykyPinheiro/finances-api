package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.Nature;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "account", schema = "accounting")
class AccountJpaEntity {
  @Id private UUID id;
  private UUID financialEntityId;
  private UUID parentId;
  private String code;
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(name = "account_type")
  private AccountType type;

  @Enumerated(EnumType.STRING)
  private Nature nature;

  private boolean analytical;
  private boolean active;

  protected AccountJpaEntity() {
    // Exigido pelo JPA.
  }

  static AccountJpaEntity from(Account a) {
    AccountJpaEntity e = new AccountJpaEntity();
    e.id = a.id();
    e.financialEntityId = a.entityId().value();
    e.parentId = a.parentId();
    e.code = a.code();
    e.name = a.name();
    e.type = a.type();
    e.nature = a.nature();
    e.analytical = a.analytical();
    e.active = a.active();
    return e;
  }

  Account toDomain() {
    return new Account(
        id,
        new FinancialEntityId(financialEntityId),
        parentId,
        code,
        name,
        type,
        nature,
        analytical,
        active);
  }
}
