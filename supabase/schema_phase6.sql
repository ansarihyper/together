-- MZS Phase 6: Synced Movie Player Schema, RLS & Realtime
-- Run this entire script in Supabase Dashboard -> SQL Editor -> New Query
-- (after running schema.sql, schema_phase3.sql, schema_phase4.sql, and schema_phase5.sql).
-- This script is idempotent and safe to re-run.
-- Note: Video files stay locally on each device. No video files or storage buckets are uploaded.

-- ---------------------------------------------------------------------------
-- 1. Ensure room membership helper & server clock RPC exist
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

create or replace function public.server_time_ms()
returns bigint
language sql
stable
security definer
set search_path = public
as $$
    select (extract(epoch from clock_timestamp()) * 1000)::bigint;
$$;

revoke all on function public.is_room_member(uuid) from public;
grant execute on function public.is_room_member(uuid) to authenticated;

revoke all on function public.server_time_ms() from public;
grant execute on function public.server_time_ms() to authenticated;

-- ---------------------------------------------------------------------------
-- 2. Table: watch_sessions
-- ---------------------------------------------------------------------------
create table if not exists public.watch_sessions (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.rooms (id) on delete cascade,
    started_by uuid not null references public.profiles (id) on delete cascade,
    file_name text not null check (char_length(btrim(file_name)) > 0),
    file_size bigint not null default 0 check (file_size >= 0),
    duration_ms bigint not null default 0 check (duration_ms >= 0),
    started_at timestamptz not null default now(),
    ended_at timestamptz
);

create index if not exists idx_watch_sessions_room_started_at
    on public.watch_sessions (room_id, started_at desc);

create index if not exists idx_watch_sessions_room_active
    on public.watch_sessions (room_id)
    where ended_at is null;

-- ---------------------------------------------------------------------------
-- 3. Row Level Security (RLS): only the two room members can read/write
-- ---------------------------------------------------------------------------
alter table public.watch_sessions enable row level security;

grant select, insert, update, delete on public.watch_sessions to authenticated;

drop policy if exists "watch_sessions_select_room_members" on public.watch_sessions;
create policy "watch_sessions_select_room_members"
    on public.watch_sessions
    for select
    to authenticated
    using (public.is_room_member(room_id));

drop policy if exists "watch_sessions_insert_room_members" on public.watch_sessions;
create policy "watch_sessions_insert_room_members"
    on public.watch_sessions
    for insert
    to authenticated
    with check (
        public.is_room_member(room_id)
        and started_by = auth.uid()
    );

drop policy if exists "watch_sessions_update_room_members" on public.watch_sessions;
create policy "watch_sessions_update_room_members"
    on public.watch_sessions
    for update
    to authenticated
    using (public.is_room_member(room_id))
    with check (public.is_room_member(room_id));

drop policy if exists "watch_sessions_delete_room_members" on public.watch_sessions;
create policy "watch_sessions_delete_room_members"
    on public.watch_sessions
    for delete
    to authenticated
    using (public.is_room_member(room_id));

-- ---------------------------------------------------------------------------
-- 4. Enable Supabase Realtime on watch_sessions
-- ---------------------------------------------------------------------------
alter table public.watch_sessions replica identity full;

do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'watch_sessions'
    ) then
        alter publication supabase_realtime add table public.watch_sessions;
    end if;
end;
$$;
