package com.finances.finance.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.UUID;

public record Operation(UUID id, FinancialEntityId entityId, OperationType type, LocalDate date,
                        String description, Money amount, UUID sourceAccountId, UUID destinationAccountId,
                        UUID journalEntryId) {
}