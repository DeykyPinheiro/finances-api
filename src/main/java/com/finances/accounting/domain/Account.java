package com.finances.accounting.domain;

import com.finances.FinancialEntityId;
import java.util.Objects;
import java.util.UUID;

/** nature pode divergir do padrão do tipo para permitir contas redutoras. */
public record Account(
    UUID id,
    FinancialEntityId entityId,
    UUID parentId,
    String code,
    String name,
    AccountType type,
    Nature nature,
    boolean analytical,
    boolean active) {

  public Account {
    Objects.requireNonNull(id);
    Objects.requireNonNull(entityId);
    Objects.requireNonNull(type);
    Objects.requireNonNull(nature);
    if (!isValidCode(code)) {
      throw new AccountingException("Failed to validate account code");
    }
    if (name == null || name.isBlank() || name.length() > 120) {
      throw new AccountingException("Failed to validate account name");
    }
    if (id.equals(parentId)) {
      throw new AccountingException("Failed to set account as its own parent");
    }
  }

  public void ensureCanHaveChild(AccountType childType) {
    if (analytical || !active || type != childType) {
      throw new AccountingException("Failed to attach child account to parent");
    }
  }

  public boolean canReceiveEntries() {
    return analytical && active;
  }

  public Account movedTo(UUID newParentId) {
    return new Account(id, entityId, newParentId, code, name, type, nature, analytical, active);
  }

  public Account renamedTo(String newName) {
    return new Account(id, entityId, parentId, code, newName, type, nature, analytical, active);
  }

  public Account deactivated() {
    return new Account(id, entityId, parentId, code, name, type, nature, analytical, false);
  }

  private static boolean isValidCode(String code) {
    if (code == null || code.isEmpty() || code.length() > 40) {
      return false;
    }
    boolean expectDigit = true;
    for (int i = 0; i < code.length(); i++) {
      char c = code.charAt(i);
      if (c >= '0' && c <= '9') {
        expectDigit = false;
      } else if (c == '.' && !expectDigit) {
        expectDigit = true;
      } else {
        return false;
      }
    }
    return !expectDigit;
  }
}
