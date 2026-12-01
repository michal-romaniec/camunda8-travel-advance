-- Currency rates from NBP (table A)
CREATE TABLE IF NOT EXISTS currency_rate (
    currency      VARCHAR(3)     NOT NULL,
    unit          INTEGER        NOT NULL DEFAULT 1,
    table_date    DATE           NOT NULL,
    table_id      VARCHAR(32)    NOT NULL,
    rate          DECIMAL(10, 4) NOT NULL,
    created_at     TIMESTAMP      NOT NULL,
    PRIMARY KEY (currency, table_date)
);

-- Advance requests status
CREATE TABLE IF NOT EXISTS travel_advance (
    process_instance_key BIGINT        PRIMARY KEY,
    requester            VARCHAR(64),
    trip_type            VARCHAR(16),
    purpose              VARCHAR(200),
    amount               DECIMAL(12, 2),
    currency             VARCHAR(3),
    amount_pln           DECIMAL(12, 2),
    exchange_rate        DECIMAL(10, 4),
    approval_required    BOOLEAN,
    manager              VARCHAR(64),
    decision             VARCHAR(16),
    decision_comment     VARCHAR(500),
    payment_date         DATE,
    paid_amount          DECIMAL(12, 2),
    payment_currency     VARCHAR(3),
    bank_account         VARCHAR(40),
    status               VARCHAR(16)   NOT NULL,
    updated_at           TIMESTAMP     NOT NULL
);
