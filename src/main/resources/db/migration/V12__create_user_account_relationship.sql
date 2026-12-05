alter table accounts
    add column owner_id uuid
        check ((type = 'CUSTOMER' and owner_id is not null)
            or (type = 'EXTERNAL' and owner_id is null));

alter table accounts
add constraint fk_accounts_user
foreign key (owner_id) references users (id);

