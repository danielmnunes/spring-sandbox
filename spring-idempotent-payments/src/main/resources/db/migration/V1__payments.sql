CREATE TABLE payments (
    id UUID PRIMARY KEY,
    amount NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL CHECK (currency = 'BRL'),
    status VARCHAR(20) NOT NULL CHECK (status = 'CONFIRMED')
);

CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(255) PRIMARY KEY,
    request_hash CHAR(64) NOT NULL,
    payment_id UUID NOT NULL REFERENCES payments(id) DEFERRABLE INITIALLY DEFERRED,
    response_status INTEGER NOT NULL,
    response_body TEXT NOT NULL,
    response_location TEXT NOT NULL
);
