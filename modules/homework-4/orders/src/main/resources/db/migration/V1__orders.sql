CREATE TABLE orders (
    id uuid PRIMARY KEY,
    user_id varchar(64) NOT NULL,
    amount numeric(18, 2) NOT NULL CHECK (amount > 0),
    description varchar(500) NOT NULL,
    status varchar(12) NOT NULL CHECK (status IN ('NEW', 'FINISHED', 'CANCELLED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX orders_by_owner ON orders (user_id, created_at DESC, id DESC);

CREATE TABLE outbox (
    order_id uuid PRIMARY KEY REFERENCES orders(id),
    payload text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz
);

CREATE INDEX outbox_pending ON outbox (created_at, order_id) WHERE published_at IS NULL;
