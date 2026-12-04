-- V7: main vs limited admins, and the table Spring Security uses for "remember me" tokens.
alter table users add column admin_level varchar(16);
update users set admin_level = 'MAIN' where role_id in (select id from roles where name = 'COLLEGE_ADMIN');

create table persistent_logins (
    username  varchar(64) not null,
    series    varchar(64) primary key,
    token     varchar(64) not null,
    last_used timestamp   not null
);
