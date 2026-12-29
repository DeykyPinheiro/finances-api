package com.finances.finance.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.application.ChartOfAccounts;
import com.finances.accounting.application.Ledger;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Side;
import com.finances.finance.domain.Operation;
import com.finances.finance.domain.OperationRepository;
import com.finances.finance.domain.OperationType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Operations {

    public record NewOperation(OperationType type, LocalDate date, String description, Money amount,
                               UUID sourceAccountId, UUID destinationAccountId, String idempotencyKey) {}

    private final ChartOfAccounts chart;
    private final Ledger ledger;
    private final OperationRepository repository;

    public Operations(ChartOfAccounts chart, Ledger ledger, OperationRepository repository) {
        this.chart = chart;
        this.ledger = ledger;
        this.repository = repository;
    }

    public Operation register(FinancialEntityId entityId, NewOperation command) {
        requireValidAccounts(entityId, command);
        JournalEntry entry = ledger.post(entityId, new Ledger.NewEntry(
                command.date(),
                command.description(),
                "operation:" + command.idempotencyKey(),
                List.of(
                        new JournalLine(command.destinationAccountId(), Side.DEBIT, command.amount()),
                        new JournalLine(command.sourceAccountId(), Side.CREDIT, command.amount()))));

        var existing = repository.findByJournalEntry(entityId, entry.id());
        if (existing.isPresent()) {
            if (existing.get().type() != command.type()) {
                throw new IllegalArgumentException("Failed to reuse idempotency key with a different request");
            }
            return existing.get();
        }
        Operation operation = new Operation(UUID.randomUUID(), entityId, command.type(), command.date(),
                command.description(), command.amount(), command.sourceAccountId(),
                command.destinationAccountId(), entry.id());
        repository.add(operation);
        return operation;
    }

    @Transactional(readOnly = true)
    public Optional<Operation> find(FinancialEntityId entityId, UUID id) {
        return repository.findById(entityId, id);
    }

    private void requireValidAccounts(FinancialEntityId entityId, NewOperation command) {
        if (command.sourceAccountId().equals(command.destinationAccountId())) {
            throw new IllegalArgumentException("Failed to use the same account as source and destination");
        }
        Map<UUID, AccountType> types = chart.tree(entityId).stream()
                .flatMap(this::flatten)
                .collect(Collectors.toMap(Account::id, Account::type));
        AccountType source = types.get(command.sourceAccountId());
        AccountType destination = types.get(command.destinationAccountId());
        if (source == null || destination == null || !command.type().accepts(source, destination)) {
            throw new IllegalArgumentException("Failed to validate operation accounts");
        }
    }

    private Stream<Account> flatten(ChartOfAccounts.Node node) {
        return Stream.concat(Stream.of(node.account()), node.children().stream().flatMap(this::flatten));
    }
}