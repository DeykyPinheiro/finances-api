CREATE TABLE accounting_period
(
    id                  uuid                     PRIMARY KEY,
    financial_entity_id uuid                     NOT NULL,
    period_code         varchar(7)               NOT NULL,
    status              varchar(10)              NOT NULL,
    changed_at          timestamp with time zone NOT NULL,
    reason              varchar(255)             NOT NULL,

    CONSTRAINT uk_accounting_period_entity_period UNIQUE (financial_entity_id, period_code),
    CONSTRAINT ck_accounting_period_status CHECK (status IN ('OPEN', 'CLOSED'))
);
