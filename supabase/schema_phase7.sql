-- MZS Phase 7: Video & Voice Call Signaling Schema, RLS & Realtime
-- Run this entire script in Supabase Dashboard -> SQL Editor -> New Query
-- (after running schema.sql through schema_phase6.sql).
-- This script is idempotent and safe to re-run.
-- Note: LiveKit API keys/secrets live ONLY in Supabase Edge Function secrets.

-- ---------------------------------------------------------------------------
-- 1. Ensure room membership helper exists
-- ---------------------------------------------------------------------------
create or replace function public.is_room_member(target_room_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1
        from public.rooms r
        where r.id = target_room_id
          and (r.owner_id = auth.uid() or r.partner_id = auth.uid())
    );
$$;

revoke all on function public.is_room_member(uuid) from public;
grant execute on function public.is_room_member(uuid) to authenticated;

-- ---------------------------------------------------------------------------
-- 2. Table: call_sessions
-- ---------------------------------------------------------------------------
create table if not exists public.call_sessions (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.rooms (id) on delete cascade,
    started_by uuid not null references public.profiles (id) on delete cascade,
    type text not null check (type in ('video', 'voice')),
    status text not null default 'ringing' check (status in ('ringing', 'active', 'ended', 'missed')),
    started_at timestamptz not null default now(),
    ended_at timestamptz
);

create index if not exists idx_call_sessions_room_started_at
    on public.call_sessions (room_id, started_at desc);

create index if not exists idx_call_sessions_room_open
    on public.call_sessions (room_id)
    where status in ('ringing', 'active');

-- ---------------------------------------------------------------------------
-- 3. Row Level Security (RLS): only the two room members can read/write
-- ---------------------------------------------------------------------------
alter table public.call_sessions enable row level security;

grant select, insert, update, delete on public.call_sessions to authenticated;

drop policy if exists "call_sessions_select_room_members" on public.call_sessions;
create policy "call_sessions_select_room_members"
    on public.call_sessions
    for select
    to authenticated
    using (public.is_room_member(room_id));

drop policy if exists "call_sessions_insert_room_members" on public.call_sessions;
create policy "call_sessions_insert_room_members"
    on public.call_sessions
    for insert
    to authenticated
    with check (
        public.is_room_member(room_id)
        and started_by = auth.uid()
    );

drop policy if exists "call_sessions_update_room_members" on public.call_sessions;
create policy "call_sessions_update_room_members"
    on public.call_sessions
    for update
    to authenticated
    using (public.is_room_member(room_id))
    with check (public.is_room_member(room_id));

drop policy if exists "call_sessions_delete_room_members" on public.call_sessions;
create policy "call_sessions_delete_room_members"
    on public.call_sessions
    for delete
    to authenticated
    using (public.is_room_member(room_id));

-- ---------------------------------------------------------------------------
-- 4. Enable Supabase Realtime on call_sessions
-- ---------------------------------------------------------------------------
alter table public.call_sessions replica identity full;

do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'call_sessions'
    ) then
        alter publication supabase_realtime add table public.call_sessions;
    end if;
end;
$$;
