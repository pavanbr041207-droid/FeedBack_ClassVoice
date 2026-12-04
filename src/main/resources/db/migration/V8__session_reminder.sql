-- V8: remember that the "closing soon" reminder was already sent for a session.
alter table feedback_sessions add column reminder_notified_at timestamp with time zone;
