alter table accounts
    add column owner_id uuid;

alter table accounts
add constraint fk_accounts_user
foreign key (owner_id) references users (id);

alter table accounts
add constraint chk_accounts_owner
    check ((type = 'CUSTOMER' and owner_id is not null)
            or (type = 'EXTERNAL' and owner_id is null));

create index idx_accounts_owner_id on accounts(owner_id);
