ALTER TABLE transaction DROP CONSTRAINT fk_transaction_account_id;
DROP TABLE account;

CREATE TABLE account
(
    id                  uuid         PRIMARY KEY,
    financial_entity_id uuid         NOT NULL,
    parent_id           uuid,
    code                varchar(40)  NOT NULL,
    name                varchar(120) NOT NULL,
    account_type        varchar(20)  NOT NULL,
    nature              varchar(10)  NOT NULL,
    analytical          boolean      NOT NULL,
    active              boolean      NOT NULL,

    CONSTRAINT uk_account_code UNIQUE (financial_entity_id, code),
    CONSTRAINT uk_account_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT fk_account_parent FOREIGN KEY (financial_entity_id, parent_id)
        REFERENCES account (financial_entity_id, id)
);