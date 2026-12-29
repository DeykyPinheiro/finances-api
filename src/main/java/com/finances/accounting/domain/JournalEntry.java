package com.finances.accounting.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Lançamento confirmado: só existe se estiver balanceado e não pode ser alterado. */
public final class JournalEntry {

    private final UUID id;
    private final FinancialEntityId financialEntityId;
    private final LocalDate entryDate;
    private final Instant postedAt;
    private final String description;
    private final String idempotencyKey;
    private final UUID reversalOf;
    private final List<JournalLine> lines;

    private JournalEntry(UUID id, FinancialEntityId financialEntityId, LocalDate entryDate, Instant postedAt,
                         String description, String idempotencyKey, UUID reversalOf, List<JournalLine> lines) {
        this.id = Objects.requireNonNull(id, "id");
        this.financialEntityId = Objects.requireNonNull(financialEntityId, "financialEntityId");
        this.entryDate = Objects.requireNonNull(entryDate, "entryDate");
        this.postedAt = Objects.requireNonNull(postedAt, "postedAt");
        this.description = requireText(description, "A descrição é obrigatória");
        this.idempotencyKey = requireText(idempotencyKey, "A chave de idempotência é obrigatória");
        this.reversalOf = reversalOf;
        this.lines = List.copyOf(lines);
        requireBalanced(this.lines);
    }

    public static JournalEntry post(FinancialEntityId financialEntityId, LocalDate entryDate, Instant postedAt,
                                    String description, String idempotencyKey, List<JournalLine> lines) {
        return new JournalEntry(UUID.randomUUID(), financialEntityId, entryDate, postedAt,
                description, idempotencyKey, null, lines);
    }

    public static JournalEntry reconstitute(UUID id, FinancialEntityId financialEntityId, LocalDate entryDate,
                                            Instant postedAt, String description, String idempotencyKey, UUID reversalOf,
                                            List<JournalLine> lines) {
        return new JournalEntry(id, financialEntityId, entryDate, postedAt,
                description, idempotencyKey, reversalOf, lines);
    }

    public JournalEntry reverse(LocalDate reversalDate, Instant reversedAt, String reason, String key) {
        List<JournalLine> inverted = lines.stream().map(JournalLine::reversed).toList();
        return new JournalEntry(UUID.randomUUID(), financialEntityId, reversalDate, reversedAt,
                reason, key, id, inverted);
    }

    private static void requireBalanced(List<JournalLine> lines) {
        if (lines.size() < 2) {
            throw new AccountingException("O lançamento precisa de pelo menos duas linhas");
        }
        Money zero = Money.zero(lines.get(0).value().currency());
        Money debits = total(lines, Side.DEBIT, zero);
        Money credits = total(lines, Side.CREDIT, zero);
        if (!debits.equals(credits)) {
            throw new AccountingException("Débitos e créditos não fecham");
        }
    }

    private static Money total(List<JournalLine> lines, Side side, Money zero) {
        return lines.stream()
                .filter(line -> line.side() == side)
                .map(JournalLine::value)
                .reduce(zero, Money::add);
    }

    private static String requireText(String text, String message) {
        if (text == null || text.isBlank()) {
            throw new AccountingException(message);
        }
        return text;
    }

    public UUID id() {
        return id;
    }

    public FinancialEntityId financialEntityId() {
        return financialEntityId;
    }

    public LocalDate entryDate() {
        return entryDate;
    }

    public Instant postedAt() {
        return postedAt;
    }

    public String description() {
        return description;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public Optional<UUID> reversalOf() {
        return Optional.ofNullable(reversalOf);
    }

    public List<JournalLine> lines() {
        return lines;
    }
}