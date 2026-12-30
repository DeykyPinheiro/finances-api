package com.finances.accounting.domain;

import com.finances.FinancialEntityId;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JournalEntryRepository {

  /** Somente inclusão: lançamento confirmado nunca é atualizado. */
  void add(JournalEntry entry);

  Optional<JournalEntry> findById(FinancialEntityId entityId, UUID id);

  Optional<JournalEntry> findByIdempotencyKey(FinancialEntityId entityId, String key);

  boolean isReversed(FinancialEntityId entityId, UUID id);

  List<JournalEntry> findByPeriod(FinancialEntityId entityId, LocalDate from, LocalDate to);

  List<JournalEntry> findUpTo(FinancialEntityId entityId, LocalDate asOf);
}
