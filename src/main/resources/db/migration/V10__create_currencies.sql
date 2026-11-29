create table currencyLimits (
    code varchar(3) not null,
    daily_limit numeric(14,2) not null check (daily_limit > 0),
    per_transaction_limit numeric(14,2) not null check (per_transaction_limit > 0),
    check (per_transaction_limit <= daily_limit)
);

insert into currencyLimits values ('EUR', 10000, 1000);

alter table accounts
    add constraint fk_currencies
    foreign key (currency) references currencyLimits (code);

