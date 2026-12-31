CREATE TABLE obligation
(
    id                   uuid                     PRIMARY KEY,
    financial_entity_id  uuid                     NOT NULL,
    direction            varchar(15)              NOT NULL,
    description          varchar(255)             NOT NULL,
    origin_operation_id  uuid,
    accrual_date         date                     NOT NULL,
    due_date             date                     NOT NULL,
    original_amount      numeric(19, 4)           NOT NULL,
    adjustment_amount    numeric(19, 4)           NOT NULL,
    settled_amount       numeric(19, 4)           NOT NULL,
    currency             varchar(3)               NOT NULL,
    last_settlement_date date,
    cancelled_at         timestamp with time zone,
    cancellation_reason  varchar(255),
    idempotency_key      varchar(100)             NOT NULL,

    CONSTRAINT uk_obligation_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_obligation_idempotency UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT ck_obligation_direction CHECK (direction IN ('PAYABLE', 'RECEIVABLE')),
    CONSTRAINT ck_obligation_original_amount CHECK (original_amount > 0),
    CONSTRAINT ck_obligation_total_amount CHECK (original_amount + adjustment_amount > 0),
    CONSTRAINT ck_obligation_settled_amount CHECK (settled_amount >= 0),
    CONSTRAINT ck_obligation_settled_amount_limit CHECK (settled_amount <= original_amount + adjustment_amount),
    CONSTRAINT ck_obligation_settlement_date CHECK ((settled_amount = 0) = (last_settlement_date IS NULL)),
    CONSTRAINT ck_obligation_cancellation CHECK ((cancelled_at IS NULL) = (cancellation_reason IS NULL))
);

CREATE INDEX ix_obligation_due_date ON obligation (financial_entity_id, due_date);
