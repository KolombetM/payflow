create table outbox_events (
    id uuid primary key,
    aggregate_type varchar(50) not null,
    aggregate_id uuid not null,
    event_type varchar(50) not null check (event_type in ('PAYMENT_COMPLETED')),
    payload jsonb not null,
    created_at timestamptz not null,
    published_at timestamptz
);

create index idx_partial_created_at on outbox_events(created_at) where published_at is null;