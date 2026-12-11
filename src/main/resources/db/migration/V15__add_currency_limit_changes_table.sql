create table currency_limit_changes (
    id uuid primary key,
    currency varchar(3) not null references currency_limits(code),
    old_daily_limit numeric(14,2) not null,
    old_per_transaction_limit numeric(14,2) not null,
    new_daily_limit numeric(14,2) not null,
    new_per_transaction_limit numeric(14,2) not null,
    changed_by uuid not null references users(id),
    changed_at timestamptz not null,
    reason varchar(500) not null
);

create index currency_changed_idx on currency_limit_changes(currency, changed_at);

create function forbid_append_only_change() returns trigger
    language plpgsql as $$
begin
    raise exception '% is append-only', TG_TABLE_NAME;
end;
$$;

create trigger currency_limit_changes_no_update_delete
    before update or delete on currency_limit_changes
    for each row execute function forbid_append_only_change();

create trigger currency_limit_changes_no_truncate
    before truncate on currency_limit_changes
    for each statement execute function forbid_append_only_change();