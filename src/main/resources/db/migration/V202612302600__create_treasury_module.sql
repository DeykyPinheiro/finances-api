CREATE SCHEMA IF NOT EXISTS treasury;

CREATE TABLE treasury.treasury_account
(
    id                  uuid         PRIMARY KEY,
    financial_entity_id uuid         NOT NULL,
    account_id          uuid         NOT NULL,
    account_kind        varchar(20)  NOT NULL,
    active              boolean      NOT NULL,
    CONSTRAINT uk_treasury_account_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_treasury_account_ledger_account UNIQUE (financial_entity_id, account_id),
    CONSTRAINT ck_treasury_account_kind CHECK (account_kind IN ('CASH', 'BANK', 'CREDIT_CARD')),
    CONSTRAINT fk_treasury_account_ledger_account FOREIGN KEY (financial_entity_id, account_id)
        REFERENCES accounting.account (financial_entity_id, id)
);

CREATE INDEX ix_treasury_account_active
    ON treasury.treasury_account (financial_entity_id, active, account_kind);

CREATE TABLE treasury.reconciliation
(
    id                  uuid           PRIMARY KEY,
    financial_entity_id uuid           NOT NULL,
    treasury_account_id uuid           NOT NULL,
    period_from         date           NOT NULL,
    period_to           date           NOT NULL,
    external_amount     numeric(19, 4) NOT NULL,
    ledger_amount       numeric(19, 4) NOT NULL,
    difference_amount   numeric(19, 4) NOT NULL,
    currency            varchar(3)     NOT NULL,
    reason              varchar(255)   NOT NULL,
    idempotency_key     varchar(100)   NOT NULL,
    CONSTRAINT uk_reconciliation_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_reconciliation_idempotency UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT ck_reconciliation_period CHECK (period_from <= period_to),
    CONSTRAINT ck_reconciliation_difference CHECK (difference_amount = external_amount - ledger_amount),
    CONSTRAINT fk_reconciliation_treasury_account FOREIGN KEY (financial_entity_id, treasury_account_id)
        REFERENCES treasury.treasury_account (financial_entity_id, id)
);

CREATE INDEX ix_reconciliation_account_period
    ON treasury.reconciliation (financial_entity_id, treasury_account_id, period_to DESC);

CREATE TABLE treasury.reconciliation_item
(
    id                  uuid           PRIMARY KEY,
    financial_entity_id uuid           NOT NULL,
    reconciliation_id   uuid           NOT NULL,
    sequence_number     integer        NOT NULL,
    statement_reference varchar(120)   NOT NULL,
    statement_date      date           NOT NULL,
    statement_amount    numeric(19, 4) NOT NULL,
    journal_entry_id    uuid,
    ledger_amount       numeric(19, 4),
    currency            varchar(3)     NOT NULL,
    status              varchar(40)    NOT NULL,
    CONSTRAINT uk_reconciliation_item_sequence UNIQUE (financial_entity_id, reconciliation_id, sequence_number),
    CONSTRAINT ck_reconciliation_item_sequence CHECK (sequence_number > 0),
    CONSTRAINT ck_reconciliation_item_status CHECK (status IN (
        'MATCHED', 'MISSING_IN_LEDGER', 'MISSING_IN_STATEMENT', 'DUPLICATE_STATEMENT_LINE',
        'UNKNOWN_LEDGER_ENTRY', 'DIVERGENT_AMOUNT_OR_DATE')),
    CONSTRAINT fk_reconciliation_item_parent FOREIGN KEY (financial_entity_id, reconciliation_id)
        REFERENCES treasury.reconciliation (financial_entity_id, id)
);

CREATE INDEX ix_reconciliation_item_status
    ON treasury.reconciliation_item (financial_entity_id, reconciliation_id, status);
