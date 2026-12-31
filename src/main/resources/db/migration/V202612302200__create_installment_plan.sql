CREATE TABLE installment_plan
(
    id                   uuid                     PRIMARY KEY,
    financial_entity_id  uuid                     NOT NULL,
    direction            varchar(15)              NOT NULL,
    description          varchar(255)             NOT NULL,
    origin_operation_id  uuid,
    accrual_date         date                     NOT NULL,
    principal_amount     numeric(19, 4)           NOT NULL,
    interest_amount      numeric(19, 4)           NOT NULL,
    down_payment_amount  numeric(19, 4)           NOT NULL,
    down_payment_due_date date,
    interest_treatment   varchar(15)              NOT NULL,
    currency             varchar(3)               NOT NULL,
    idempotency_key      varchar(100)             NOT NULL,
    supersedes_plan_id   uuid,
    renegotiation_reason varchar(255),

    CONSTRAINT uk_installment_plan_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_installment_plan_idempotency UNIQUE (financial_entity_id, idempotency_key),
    CONSTRAINT fk_installment_plan_supersedes FOREIGN KEY (financial_entity_id, supersedes_plan_id)
        REFERENCES installment_plan (financial_entity_id, id),
    CONSTRAINT ck_installment_plan_direction CHECK (direction IN ('PAYABLE', 'RECEIVABLE')),
    CONSTRAINT ck_installment_plan_interest_treatment CHECK (interest_treatment IN ('EMBEDDED', 'HIGHLIGHTED')),
    CONSTRAINT ck_installment_plan_principal CHECK (principal_amount > 0),
    CONSTRAINT ck_installment_plan_interest CHECK (interest_amount >= 0),
    CONSTRAINT ck_installment_plan_down_payment CHECK (down_payment_amount >= 0 AND down_payment_amount <= principal_amount),
    CONSTRAINT ck_installment_plan_down_payment_date CHECK ((down_payment_amount = 0) = (down_payment_due_date IS NULL)),
    CONSTRAINT ck_installment_plan_renegotiation CHECK ((supersedes_plan_id IS NULL) = (renegotiation_reason IS NULL))
);

CREATE TABLE installment
(
    id                   uuid           PRIMARY KEY,
    financial_entity_id  uuid           NOT NULL,
    plan_id              uuid           NOT NULL,
    sequence_number      integer        NOT NULL,
    installment_type     varchar(20)    NOT NULL,
    due_date             date           NOT NULL,
    principal_amount     numeric(19, 4) NOT NULL,
    interest_amount      numeric(19, 4) NOT NULL,
    currency             varchar(3)     NOT NULL,
    obligation_id        uuid           NOT NULL,
    payment_account_id   uuid,

    CONSTRAINT uk_installment_plan_sequence UNIQUE (financial_entity_id, plan_id, sequence_number),
    CONSTRAINT uk_installment_obligation UNIQUE (financial_entity_id, obligation_id),
    CONSTRAINT fk_installment_plan FOREIGN KEY (financial_entity_id, plan_id)
        REFERENCES installment_plan (financial_entity_id, id),
    CONSTRAINT fk_installment_obligation FOREIGN KEY (financial_entity_id, obligation_id)
        REFERENCES obligation (financial_entity_id, id),
    CONSTRAINT fk_installment_payment_account FOREIGN KEY (financial_entity_id, payment_account_id)
        REFERENCES account (financial_entity_id, id),
    CONSTRAINT ck_installment_sequence CHECK (sequence_number > 0),
    CONSTRAINT ck_installment_type CHECK (installment_type IN ('DOWN_PAYMENT', 'REGULAR')),
    CONSTRAINT ck_installment_principal CHECK (principal_amount >= 0),
    CONSTRAINT ck_installment_interest CHECK (interest_amount >= 0),
    CONSTRAINT ck_installment_amount CHECK (principal_amount + interest_amount > 0)
);

CREATE INDEX ix_installment_due_date ON installment (financial_entity_id, due_date);

CREATE TABLE installment_advance
(
    id                   uuid                     PRIMARY KEY,
    financial_entity_id  uuid                     NOT NULL,
    plan_id              uuid                     NOT NULL,
    advance_date         date                     NOT NULL,
    reason               varchar(255)             NOT NULL,
    idempotency_key      varchar(100)             NOT NULL,

    CONSTRAINT uk_installment_advance_entity_id UNIQUE (financial_entity_id, id),
    CONSTRAINT uk_installment_advance_key UNIQUE (financial_entity_id, plan_id, idempotency_key),
    CONSTRAINT fk_installment_advance_plan FOREIGN KEY (financial_entity_id, plan_id)
        REFERENCES installment_plan (financial_entity_id, id)
);

CREATE TABLE installment_advance_item
(
    id                   uuid      PRIMARY KEY,
    financial_entity_id  uuid      NOT NULL,
    advance_id           uuid      NOT NULL,
    installment_id       uuid      NOT NULL,
    sequence_number      integer   NOT NULL,

    CONSTRAINT uk_advance_item_sequence UNIQUE (advance_id, sequence_number),
    CONSTRAINT uk_advance_item_installment UNIQUE (financial_entity_id, installment_id),
    CONSTRAINT fk_advance_item_advance FOREIGN KEY (financial_entity_id, advance_id)
        REFERENCES installment_advance (financial_entity_id, id),
    CONSTRAINT fk_advance_item_installment FOREIGN KEY (financial_entity_id, installment_id)
        REFERENCES installment (financial_entity_id, id),
    CONSTRAINT ck_advance_item_sequence CHECK (sequence_number > 0)
);
