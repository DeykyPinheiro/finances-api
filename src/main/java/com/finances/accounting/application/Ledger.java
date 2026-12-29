package com.finances.accounting.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import com.finances.accounting.domain.JournalLine;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Ledger {

    public record NewEntry(LocalDate date, String description, String idempotencyKey, List<JournalLine> lines) {}

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;

    public Ledger(AccountRepository accounts, JournalEntryRepository entries) {
        this.accounts = accounts;
        this.entries = entries;
    }

    public JournalEntry post(FinancialEntityId entityId, NewEntry command) {
        // o mesmo lock do plano de contas serializa lançamentos, desativações e reprocessamentos
        accounts.lockChart(entityId);
        var existing = entries.findByIdempotencyKey(entityId, command.idempotencyKey());
        if (existing.isPresent()) {
            return requireSameRequest(existing.get(), command);
        }
        JournalEntry entry = JournalEntry.post(entityId, command.date(), Instant.now(),
                command.description(), command.idempotencyKey(), command.lines());
        requirePostableAccounts(entityId, entry.lines());
        entries.add(entry);
        return entry;
    }

    /** Não exige conta ativa: um erro precisa poder ser estornado mesmo após a desativação. */
    public JournalEntry reverse(FinancialEntityId entityId, UUID entryId, LocalDate date, String reason,
                                String idempotencyKey) {
        accounts.lockChart(entityId);
        var existing = entries.findByIdempotencyKey(entityId, idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().reversalOf().equals(java.util.Optional.of(entryId))) {
                throw new AccountingException("Failed to reuse idempotency key with a different request");
            }
            return existing.get();
        }
        JournalEntry original = entries.findById(entityId, entryId)
                .orElseThrow(() -> new AccountingException("Failed to find journal entry"));
        if (entries.isReversed(entityId, entryId)) {
            throw new AccountingException("Failed to reverse an already reversed journal entry");
        }
        JournalEntry reversal = original.reverse(date, Instant.now(), reason, idempotencyKey);
        entries.add(reversal);
        return reversal;
    }

    private JournalEntry requireSameRequest(JournalEntry entry, NewEntry command) {
        boolean same = entry.reversalOf().isEmpty()
                && entry.entryDate().equals(command.date())
                && entry.description().equals(command.description())
                && entry.lines().equals(command.lines());
        if (!same) {
            throw new AccountingException("Failed to reuse idempotency key with a different request");
        }
        return entry;
    }

    private void requirePostableAccounts(FinancialEntityId entityId, List<JournalLine> lines) {
        Set<UUID> postable = accounts.findAll(entityId).stream()
                .filter(Account::canReceiveEntries)
                .map(Account::id)
                .collect(Collectors.toSet());
        if (!lines.stream().allMatch(line -> postable.contains(line.accountId()))) {
            throw new AccountingException("Failed to post entry to a non postable account");
        }
    }
}