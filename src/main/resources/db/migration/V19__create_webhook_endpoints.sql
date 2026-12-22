create table webhook_endpoints (
    id         uuid primary key,
    owner_id   uuid          not null,
    url        varchar(2048) not null,
    secret     varchar(100)  not null,
    active     boolean       not null,
    created_at timestamptz   not null,
    constraint fk_webhook_endpoints_owner foreign key (owner_id) references users (id)
);

create index idx_webhook_endpoints_owner_id on webhook_endpoints (owner_id);