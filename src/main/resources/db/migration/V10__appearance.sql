-- V10: site appearance chosen by the main admin (colours, text size, corners, fonts, hover, glass, layout).
-- One row, always id = 1. Plain SQL that both H2 (local, tests) and PostgreSQL accept. The CHECK rules repeat
-- the allowed values of AppearanceService so a bad value can never be stored, whatever writes to the table.
create table appearance_settings (
    id         integer     not null primary key,
    palette    integer     not null,
    bg         varchar(8)  not null,
    style      varchar(8)  not null,
    glass      integer     not null,
    corners    varchar(8)  not null,
    buttons    varchar(8)  not null,
    text_size  integer     not null,
    font       integer     not null,
    hover      varchar(8)  not null,
    layout     varchar(8)  not null,
    updated_at timestamp with time zone not null,
    updated_by bigint,
    constraint appearance_one_row  check (id = 1),
    constraint appearance_palette  check (palette between 1 and 20),
    constraint appearance_bg       check (bg in ('cream', 'tint')),
    constraint appearance_style    check (style in ('solid', 'glass')),
    constraint appearance_glass    check (glass between 0 and 100 and glass % 5 = 0),
    constraint appearance_corners  check (corners in ('sharp', 'classic', 'soft')),
    constraint appearance_buttons  check (buttons in ('match', 'pill')),
    constraint appearance_text     check (text_size between 90 and 135 and text_size % 5 = 0),
    constraint appearance_font     check (font between 1 and 8),
    constraint appearance_hover    check (hover in ('sweep', 'rise', 'fade', 'lift', 'line', 'pop')),
    constraint appearance_layout   check (layout in ('open', 'boxed'))
);

insert into appearance_settings
    (id, palette, bg, style, glass, corners, buttons, text_size, font, hover, layout, updated_at)
values
    (1, 1, 'cream', 'glass', 60, 'classic', 'match', 110, 7, 'sweep', 'open', current_timestamp);
