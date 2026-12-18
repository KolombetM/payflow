create table reconciliation_runs (
    id           uuid primary key,
    trigger      varchar(20) not null,
    triggered_by uuid references users (id),
    started_at   timestamptz not null,
    finished_at  timestamptz not null,
    consistent   boolean     not null,
    constraint chk_reconciliation_runs_trigger
        check (trigger in ('SCHEDULED', 'MANUAL')),
    constraint chk_reconciliation_runs_triggered_by
        check ((trigger = 'MANUAL') = (triggered_by is not null))
);

create table reconciliation_discrepancies (
    run_id    uuid         not null references reconciliation_runs (id),
    type      varchar(40)  not null,
    reference varchar(100) not null,
    constraint pk_reconciliation_discrepancies primary key (run_id, type, reference),
    constraint chk_reconciliation_discrepancies_type
        check (type in ('UNBALANCED_CURRENCY', 'BALANCE_MISMATCH', 'PAYMENT_WITHOUT_ENTRIES'))
);

create index idx_reconciliation_runs_started_at on reconciliation_runs (started_at);

create trigger reconciliation_runs_changes_no_update_delete
    before update or delete on reconciliation_runs
    for each row execute function forbid_append_only_change();

create trigger reconciliation_runs_changes_no_truncate
    before truncate on reconciliation_runs
    for each statement execute function forbid_append_only_change();

create trigger reconciliation_discrepancies_changes_no_update_delete
    before update or delete on reconciliation_discrepancies
    for each row execute function forbid_append_only_change();

create trigger reconciliation_discrepancies_changes_no_truncate
    before truncate on reconciliation_discrepancies
    for each statement execute function forbid_append_only_change();