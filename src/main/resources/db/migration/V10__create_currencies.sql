create table currency_limits (
    code varchar(3) primary key not null,
    daily_limit numeric(14,2) not null check (daily_limit > 0),
    per_transaction_limit numeric(14,2) not null check (per_transaction_limit > 0),
    check (per_transaction_limit <= daily_limit)
);

insert into currency_limits(code, daily_limit, per_transaction_limit) values ('EUR', 10000, 1000);

alter table accounts
    add constraint fk_accounts_currenc
    foreign key (currency) references currency_limits (code);

