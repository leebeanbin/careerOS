create table users (
    id bigserial primary key,
    email varchar(255) not null unique,
    password_hash varchar(255) not null,
    name varchar(100) not null,
    status varchar(30) not null default 'ACTIVE',
    created_at timestamp not null,
    updated_at timestamp not null
);

create index idx_users_email on users (email);
