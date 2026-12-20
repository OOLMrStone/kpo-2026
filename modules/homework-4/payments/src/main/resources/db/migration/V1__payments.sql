CREATE TABLE accounts (
    user_id varchar(64) PRIMARY KEY,
    balance numeric(18, 2) NOT NULL DEFAULT 0 CHECK (balance >= 0)
);

CREATE TABLE payment_inbox (
    order_id uuid PRIMARY KEY,
    user_id varchar(64) NOT NULL,
    amount numeric(18, 2) NOT NULL CHECK (amount > 0),
    received_at timestamptz NOT NULL DEFAULT now(),
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    processed_at timestamptz
);

CREATE INDEX inbox_pending ON payment_inbox (next_attempt_at, received_at, order_id) WHERE processed_at IS NULL;

CREATE TABLE outbox (
    order_id uuid PRIMARY KEY REFERENCES payment_inbox(order_id),
    payload text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz
);

CREATE INDEX outbox_pending ON outbox (created_at, order_id) WHERE published_at IS NULL;
