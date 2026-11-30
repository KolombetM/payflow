create table users (
    id uuid primary key,
    username varchar(100) not null,
    password_hash varchar(100) not null,
    role varchar(20) not null check (role in ('ADMIN', 'USER')),
    created_at timestamptz not null default now()
)