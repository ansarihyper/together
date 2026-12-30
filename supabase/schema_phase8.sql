-- MZS Phase 8: Push Notifications (FCM Tokens) Schema & RLS
-- Run this entire script in Supabase Dashboard -> SQL Editor -> New Query
-- (after running schema.sql through schema_phase7.sql).
-- This script is idempotent and safe to re-run.
-- Note: FCM service account JSON lives ONLY in Supabase Edge Function secrets.

-- ---------------------------------------------------------------------------
-- 1. Table: fcm_tokens (one active token per user)
-- ---------------------------------------------------------------------------
create table if not exists public.fcm_tokens (
    user_id uuid primary key references public.profiles (id) on delete cascade,
    token text not null check (char_length(btrim(token)) > 0),
    updated_at timestamptz not null default now()
);

create index if not exists idx_fcm_tokens_updated_at
    on public.fcm_tokens (updated_at desc);

-- ---------------------------------------------------------------------------
-- 2. Row Level Security (RLS): users manage only their own token
-- ---------------------------------------------------------------------------
alter table public.fcm_tokens enable row level security;

grant select, insert, update, delete on public.fcm_tokens to authenticated;

drop policy if exists "fcm_tokens_select_own" on public.fcm_tokens;
create policy "fcm_tokens_select_own"
    on public.fcm_tokens
    for select
    to authenticated
    using (auth.uid() = user_id);

drop policy if exists "fcm_tokens_insert_own" on public.fcm_tokens;
create policy "fcm_tokens_insert_own"
    on public.fcm_tokens
    for insert
    to authenticated
    with check (auth.uid() = user_id);

drop policy if exists "fcm_tokens_update_own" on public.fcm_tokens;
create policy "fcm_tokens_update_own"
    on public.fcm_tokens
    for update
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "fcm_tokens_delete_own" on public.fcm_tokens;
create policy "fcm_tokens_delete_own"
    on public.fcm_tokens
    for delete
    to authenticated
    using (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 3. Database Webhooks setup (configure in Supabase Dashboard -> Database -> Webhooks)
-- Create HTTP POST webhooks pointing to:
--   https://<YOUR_PROJECT_REF>.supabase.co/functions/v1/send-push
-- Header (optional, recommended):
--   x-webhook-secret: <YOUR_WEBHOOK_SECRET>
--
-- Webhooks to create:
--   1. messages       -> Events: INSERT
--   2. call_sessions  -> Events: INSERT, UPDATE
--   3. watch_sessions -> Events: INSERT
--   4. songs          -> Events: INSERT
-- ---------------------------------------------------------------------------
