create table webhook_endpoints (
    id uuid primary key
        constraint fk_webhook_endpoints_owner references users (id),
    owner_id uuid not null references users(id),
    url varchar(2048) not null,
    secret varchar(100) not null,
    active boolean not null,
    created_at timestamptz not null
);

create index idx_webhook_endpoints_owner_id on webhook_endpoints(owner_id);