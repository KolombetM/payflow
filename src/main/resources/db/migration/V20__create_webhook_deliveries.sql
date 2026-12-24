create table webhook_deliveries (
    id uuid primary key,
    event_id uuid not null,
    endpoint_id uuid not null,
    status varchar(20) not null,
    attempts int not null,
    next_attempt_at timestamptz,
    last_attempt_at timestamptz,
    last_response_status int,
    last_error varchar(500),
    created_at timestamptz not null,
    constraint fk_webhook_deliveries_event foreign key (event_id) references outbox_events (id),
    constraint fk_webhook_deliveries_endpoint foreign key (endpoint_id) references webhook_endpoints(id),
    constraint chk_webhook_deliveries_status check (status in ('PENDING', 'SUCCEEDED', 'FAILED')),
    constraint chk_webhook_deliveries_attempts check (attempts >= 0),
    constraint uq_webhook_deliveries_event_endpoint unique (event_id, endpoint_id),
    constraint chk_webhook_deliveries_next_attempt
        check ((status = 'PENDING') = (next_attempt_at is not null))
);

create index idx_webhook_deliveries_pending on webhook_deliveries (next_attempt_at) where status = 'PENDING';