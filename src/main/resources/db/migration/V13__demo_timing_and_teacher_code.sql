-- V13: demo sessions close by time and have a separate teacher code (S-15b).
-- closes_at: after this moment the feedback form is closed. NULL (rows made before V13) means "no closing time".
-- teacher_code: the code a teacher types on the demo Reports page to open the report. NULL for rows made before V13.
alter table demo_sessions add column closes_at timestamp with time zone;
alter table demo_sessions add column teacher_code varchar(12);
create unique index uk_demo_sessions_teacher_code on demo_sessions (teacher_code);
