CREATE TABLE financial_operation
(
    id                     uuid           PRIMARY KEY,
    financial_entity_id    uuid           NOT NULL,
    operation_type         varchar(30)    NOT NULL,
    operation_date         date           NOT NULL,
    description            varchar(255)   NOT NULL,
    amount                 numeric(19, 4) NOT NULL,
    currency               varchar(3)     NOT NULL,
    source_account_id      uuid           NOT NULL,
    destination_account_id uuid           NOT NULL,
    journal_entry_id       uuid           NOT NULL,

    CONSTRAINT ck_operation_amount CHECK (amount > 0),
    CONSTRAINT uk_operation_entry UNIQUE (financial_entity_id, journal_entry_id),
    CONSTRAINT fk_operation_entry FOREIGN KEY (financial_entity_id, journal_entry_id)
        REFERENCES journal_entry (financial_entity_id, id),
    CONSTRAINT fk_operation_source FOREIGN KEY (financial_entity_id, source_account_id)
        REFERENCES account (financial_entity_id, id),
    CONSTRAINT fk_operation_destination FOREIGN KEY (financial_entity_id, destination_account_id)
        REFERENCES account (financial_entity_id, id)
);