package com.finances.treasury.domain;

public enum ReconciliationStatus {
  MATCHED,
  MISSING_IN_LEDGER,
  MISSING_IN_STATEMENT,
  DUPLICATE_STATEMENT_LINE,
  UNKNOWN_LEDGER_ENTRY,
  DIVERGENT_AMOUNT_OR_DATE
}
