create table users (
    id uuid primary key,
    email varchar(100) unique not null,
    password varchar(100) not null,
    role varchar(20) not null check (role in ('ADMIN', 'USER')),
    created_at timestamptz not null default now()
)