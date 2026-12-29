CREATE TABLE journal_entry
(
    id                  uuid                     PRIMARY KEY,
    financial_entity_id uuid                     NOT NULL,
    entry_date          date                     NOT NULL,
    posted_at           timestamp with time zone NOT NULL,
    description         varchar(255)             NOT NULL,
    idempotency_key     varchar(100)             NOT NULL,
    reversal_of         uuid,

    CONSTRAINT uk_journal_entry_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_journal_entry_idempotency UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT uk_journal_entry_reversal UNIQUE (financial_entity_id, reversal_of),
    CONSTRAINT fk_journal_entry_reversal FOREIGN KEY (financial_entity_id, reversal_of)
        REFERENCES journal_entry (financial_entity_id, id)
);

CREATE TABLE journal_line
(
    entry_id            uuid           NOT NULL,
    line_number         integer        NOT NULL,
    financial_entity_id uuid           NOT NULL,
    account_id          uuid           NOT NULL,
    side                varchar(6)     NOT NULL,
    amount              numeric(19, 4) NOT NULL,
    currency            varchar(3)     NOT NULL,

    CONSTRAINT pk_journal_line PRIMARY KEY (entry_id, line_number),
    CONSTRAINT ck_journal_line_amount CHECK (amount > 0),
    CONSTRAINT fk_journal_line_entry FOREIGN KEY (financial_entity_id, entry_id)
        REFERENCES journal_entry (financial_entity_id, id),
    CONSTRAINT fk_journal_line_account FOREIGN KEY (financial_entity_id, account_id)
        REFERENCES account (financial_entity_id, id)
);

CREATE INDEX ix_journal_line_account ON journal_line (financial_entity_id, account_id);