package com.finances.accounting.api;

import com.finances.Money;
import java.time.LocalDate;
import java.util.UUID;

public record EntryRequest(
    LocalDate date,
    String description,
    String idempotencyKey,
    UUID debitAccountId,
    UUID creditAccountId,
    Money amount) {}
