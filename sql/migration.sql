-- Run once in Supabase > SQL Editor.
-- Lets the escalation job remember when a visit last moved up a level.
alter table visits add column if not exists escalated_at timestamptz;
