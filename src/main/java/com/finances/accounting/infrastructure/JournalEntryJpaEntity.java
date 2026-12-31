package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.JournalEntry;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "journal_entry", schema = "accounting")
class JournalEntryJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private LocalDate entryDate;
  private Instant postedAt;
  private String description;
  private String idempotencyKey;
  private UUID reversalOf;

  @ElementCollection
  @CollectionTable(
      name = "journal_line",
      schema = "accounting",
      joinColumns = @JoinColumn(name = "entry_id"))
  @OrderColumn(name = "line_number")
  private List<JournalLineEmbeddable> lines = new ArrayList<>();

  protected JournalEntryJpaEntity() {
    // Exigido pelo JPA.
  }

  static JournalEntryJpaEntity from(JournalEntry entry) {
    JournalEntryJpaEntity e = new JournalEntryJpaEntity();
    e.id = entry.id();
    e.financialEntityId = entry.financialEntityId().value();
    e.entryDate = entry.entryDate();
    e.postedAt = entry.postedAt();
    e.description = entry.description();
    e.idempotencyKey = entry.idempotencyKey();
    e.reversalOf = entry.reversalOf().orElse(null);
    entry
        .lines()
        .forEach(line -> e.lines.add(JournalLineEmbeddable.from(entry.financialEntityId(), line)));
    return e;
  }

  JournalEntry toDomain() {
    return JournalEntry.reconstitute(
        new JournalEntry.Header(
            id,
            new FinancialEntityId(financialEntityId),
            entryDate,
            postedAt,
            description,
            idempotencyKey),
        reversalOf,
        lines.stream().map(JournalLineEmbeddable::toDomain).toList());
  }
}
