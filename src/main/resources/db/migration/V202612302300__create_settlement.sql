CREATE TABLE settlement
(
    id                  uuid                     PRIMARY KEY,
    financial_entity_id uuid                     NOT NULL,
    direction           varchar(15)              NOT NULL,
    settlement_date     date                     NOT NULL,
    cash_account_id     uuid                     NOT NULL,
    total_amount        numeric(19, 4)           NOT NULL,
    currency            varchar(3)               NOT NULL,
    journal_entry_id    uuid                     NOT NULL,
    idempotency_key     varchar(100)             NOT NULL,

    CONSTRAINT uk_settlement_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_settlement_idempotency UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT uk_settlement_journal_entry UNIQUE (financial_entity_id, journal_entry_id),
    CONSTRAINT ck_settlement_direction CHECK (direction IN ('PAYABLE', 'RECEIVABLE')),
    CONSTRAINT ck_settlement_total_amount CHECK (total_amount > 0),
    CONSTRAINT fk_settlement_cash_account FOREIGN KEY (financial_entity_id, cash_account_id)
        REFERENCES account (financial_entity_id, id),
    CONSTRAINT fk_settlement_journal_entry FOREIGN KEY (financial_entity_id, journal_entry_id)
        REFERENCES journal_entry (financial_entity_id, id)
);

CREATE TABLE settlement_allocation
(
    id                     uuid           PRIMARY KEY,
    financial_entity_id    uuid           NOT NULL,
    settlement_id          uuid           NOT NULL,
    sequence_number        integer        NOT NULL,
    obligation_id          uuid           NOT NULL,
    installment_id         uuid,
    obligation_account_id  uuid           NOT NULL,
    amount                 numeric(19, 4) NOT NULL,
    currency               varchar(3)     NOT NULL,

    CONSTRAINT uk_settlement_allocation_sequence UNIQUE (financial_entity_id, settlement_id, sequence_number),
    CONSTRAINT uk_settlement_allocation_obligation UNIQUE (financial_entity_id, settlement_id, obligation_id),
    CONSTRAINT ck_settlement_allocation_sequence CHECK (sequence_number > 0),
    CONSTRAINT ck_settlement_allocation_amount CHECK (amount > 0),
    CONSTRAINT fk_settlement_allocation_settlement FOREIGN KEY (financial_entity_id, settlement_id)
        REFERENCES settlement (financial_entity_id, id),
    CONSTRAINT fk_settlement_allocation_obligation FOREIGN KEY (financial_entity_id, obligation_id)
        REFERENCES obligation (financial_entity_id, id),
    CONSTRAINT fk_settlement_allocation_installment FOREIGN KEY (installment_id)
        REFERENCES installment (id),
    CONSTRAINT fk_settlement_allocation_account FOREIGN KEY (financial_entity_id, obligation_account_id)
        REFERENCES account (financial_entity_id, id)
);

CREATE INDEX ix_settlement_date ON settlement (financial_entity_id, settlement_date);
CREATE INDEX ix_settlement_allocation_obligation
    ON settlement_allocation (financial_entity_id, obligation_id);
