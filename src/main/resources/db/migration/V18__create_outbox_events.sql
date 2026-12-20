create table outbox_events (
    id uuid primary key,
    aggregate_type varchar(50) not null,
    aggregate_id uuid not null,
    event_type varchar(50) not null,
    payload jsonb not null,
    created_at timestamptz not null,
    published_at timestamptz,
    constraint chk_outbox_events_event_type check (event_type in ('PAYMENT_COMPLETED'))
);

create index idx_outbox_events_unpublished on outbox_events (created_at) where published_at is null;