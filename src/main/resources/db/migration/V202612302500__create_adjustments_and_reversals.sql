CREATE SCHEMA IF NOT EXISTS adjustments;
CREATE SCHEMA IF NOT EXISTS reversals;

CREATE TABLE adjustments.adjustment
(
    id                   uuid           PRIMARY KEY,
    financial_entity_id  uuid           NOT NULL,
    obligation_id        uuid           NOT NULL,
    adjustment_type      varchar(20)    NOT NULL,
    delta_amount         numeric(19, 4) NOT NULL,
    currency             varchar(3)     NOT NULL,
    adjustment_date      date           NOT NULL,
    reason               varchar(255)   NOT NULL,
    obligation_account_id uuid          NOT NULL,
    result_account_id    uuid           NOT NULL,
    journal_entry_id     uuid           NOT NULL,
    idempotency_key      varchar(100)   NOT NULL,

    CONSTRAINT uk_adjustment_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_adjustment_idempotency UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT uk_adjustment_journal_entry UNIQUE (financial_entity_id, journal_entry_id),
    CONSTRAINT ck_adjustment_type CHECK (adjustment_type IN ('INTEREST', 'PENALTY', 'DISCOUNT', 'CORRECTION')),
    CONSTRAINT ck_adjustment_delta CHECK (delta_amount <> 0),
    CONSTRAINT ck_adjustment_accounts CHECK (obligation_account_id <> result_account_id),
    CONSTRAINT fk_adjustment_obligation FOREIGN KEY (financial_entity_id, obligation_id)
        REFERENCES obligation.obligation (financial_entity_id, id),
    CONSTRAINT fk_adjustment_obligation_account FOREIGN KEY (financial_entity_id, obligation_account_id)
        REFERENCES accounting.account (financial_entity_id, id),
    CONSTRAINT fk_adjustment_result_account FOREIGN KEY (financial_entity_id, result_account_id)
        REFERENCES accounting.account (financial_entity_id, id),
    CONSTRAINT fk_adjustment_journal_entry FOREIGN KEY (financial_entity_id, journal_entry_id)
        REFERENCES accounting.journal_entry (financial_entity_id, id)
);

CREATE INDEX ix_adjustment_obligation ON adjustments.adjustment (financial_entity_id, obligation_id, adjustment_date);

CREATE TABLE adjustments.adjustment_reversal
(
    id                   uuid           PRIMARY KEY,
    financial_entity_id  uuid           NOT NULL,
    adjustment_id        uuid           NOT NULL,
    amount               numeric(19, 4) NOT NULL,
    currency             varchar(3)     NOT NULL,
    reversal_date        date           NOT NULL,
    reason               varchar(255)   NOT NULL,
    journal_entry_id     uuid           NOT NULL,
    idempotency_key      varchar(100)   NOT NULL,

    CONSTRAINT uk_adjustment_reversal_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_adjustment_reversal_key UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT uk_adjustment_reversal_journal UNIQUE (financial_entity_id, journal_entry_id),
    CONSTRAINT ck_adjustment_reversal_amount CHECK (amount > 0),
    CONSTRAINT fk_adjustment_reversal_adjustment FOREIGN KEY (financial_entity_id, adjustment_id)
        REFERENCES adjustments.adjustment (financial_entity_id, id),
    CONSTRAINT fk_adjustment_reversal_journal_entry FOREIGN KEY (financial_entity_id, journal_entry_id)
        REFERENCES accounting.journal_entry (financial_entity_id, id)
);

ALTER TABLE finance.financial_operation
    ADD CONSTRAINT uk_operation_entity_id UNIQUE (financial_entity_id, id);

CREATE TABLE reversals.operation_reversal
(
    id                       uuid         PRIMARY KEY,
    financial_entity_id      uuid         NOT NULL,
    operation_id             uuid         NOT NULL,
    original_journal_entry_id uuid        NOT NULL,
    reversal_journal_entry_id uuid        NOT NULL,
    reversal_date            date         NOT NULL,
    reason                   varchar(255) NOT NULL,
    idempotency_key          varchar(100) NOT NULL,

    CONSTRAINT uk_operation_reversal_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_operation_reversal_operation UNIQUE (financial_entity_id, operation_id),
    CONSTRAINT uk_operation_reversal_key UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT uk_operation_reversal_journal UNIQUE (financial_entity_id, reversal_journal_entry_id),
    CONSTRAINT ck_operation_reversal_entries CHECK (original_journal_entry_id <> reversal_journal_entry_id),
    CONSTRAINT fk_operation_reversal_operation FOREIGN KEY (financial_entity_id, operation_id)
        REFERENCES finance.financial_operation (financial_entity_id, id),
    CONSTRAINT fk_operation_reversal_original_entry FOREIGN KEY (financial_entity_id, original_journal_entry_id)
        REFERENCES accounting.journal_entry (financial_entity_id, id),
    CONSTRAINT fk_operation_reversal_reversal_entry FOREIGN KEY (financial_entity_id, reversal_journal_entry_id)
        REFERENCES accounting.journal_entry (financial_entity_id, id)
);

CREATE INDEX ix_operation_reversal_date
    ON reversals.operation_reversal (financial_entity_id, reversal_date);
