-- V11: the main admin's own colour templates (20 slots) and wider font and text-size ranges.
-- Plain SQL for both H2 and PostgreSQL. Java validates every value first, these rules are the second lock.

-- 1. appearance_settings: palette 21 to 40 mean "custom slot (palette minus 20)", more fonts, larger text.
alter table appearance_settings drop constraint appearance_palette;
alter table appearance_settings add constraint appearance_palette check (palette between 1 and 40);
alter table appearance_settings drop constraint appearance_font;
alter table appearance_settings add constraint appearance_font check (font between 1 and 24);
alter table appearance_settings drop constraint appearance_text;
alter table appearance_settings add constraint appearance_text check (text_size between 90 and 180 and text_size % 5 = 0);

-- 2. custom_palettes: exactly 20 rows, all colours empty (NULL) until the admin fills a slot.
create table custom_palettes (
    slot       integer     not null primary key,
    name       varchar(24),
    main       varchar(7),
    accent     varchar(7),
    deep       varchar(7),
    soft       varchar(7),
    tint       varchar(7),
    updated_at timestamp with time zone not null,
    updated_by bigint,
    constraint custom_palettes_slot   check (slot between 1 and 20),
    constraint custom_palettes_main   check (main is null or length(main) = 7),
    constraint custom_palettes_accent check (accent is null or length(accent) = 7),
    constraint custom_palettes_deep   check (deep is null or length(deep) = 7),
    constraint custom_palettes_soft   check (soft is null or length(soft) = 7),
    constraint custom_palettes_tint   check (tint is null or length(tint) = 7)
);

insert into custom_palettes (slot, updated_at) values (1, current_timestamp);
insert into custom_palettes (slot, updated_at) values (2, current_timestamp);
insert into custom_palettes (slot, updated_at) values (3, current_timestamp);
insert into custom_palettes (slot, updated_at) values (4, current_timestamp);
insert into custom_palettes (slot, updated_at) values (5, current_timestamp);
insert into custom_palettes (slot, updated_at) values (6, current_timestamp);
insert into custom_palettes (slot, updated_at) values (7, current_timestamp);
insert into custom_palettes (slot, updated_at) values (8, current_timestamp);
insert into custom_palettes (slot, updated_at) values (9, current_timestamp);
insert into custom_palettes (slot, updated_at) values (10, current_timestamp);
insert into custom_palettes (slot, updated_at) values (11, current_timestamp);
insert into custom_palettes (slot, updated_at) values (12, current_timestamp);
insert into custom_palettes (slot, updated_at) values (13, current_timestamp);
insert into custom_palettes (slot, updated_at) values (14, current_timestamp);
insert into custom_palettes (slot, updated_at) values (15, current_timestamp);
insert into custom_palettes (slot, updated_at) values (16, current_timestamp);
insert into custom_palettes (slot, updated_at) values (17, current_timestamp);
insert into custom_palettes (slot, updated_at) values (18, current_timestamp);
insert into custom_palettes (slot, updated_at) values (19, current_timestamp);
insert into custom_palettes (slot, updated_at) values (20, current_timestamp);
