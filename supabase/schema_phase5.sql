-- MZS Phase 5: Synced Music Player Schema, RLS, Realtime & Storage
-- Run this entire script in Supabase Dashboard -> SQL Editor -> New Query
-- (after running schema.sql, schema_phase3.sql, and schema_phase4.sql).
-- This script is idempotent and safe to re-run.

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
-- 2. Tables: songs & queue
-- ---------------------------------------------------------------------------
create table if not exists public.songs (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.rooms (id) on delete cascade,
    uploaded_by uuid not null references public.profiles (id) on delete cascade,
    title text not null check (char_length(btrim(title)) > 0),
    artist text not null default 'Unknown Artist',
    cover_url text,
    audio_url text not null,
    duration_ms bigint not null default 0 check (duration_ms >= 0),
    created_at timestamptz not null default now()
);

create index if not exists idx_songs_room_created_at
    on public.songs (room_id, created_at desc);

create table if not exists public.queue (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.rooms (id) on delete cascade,
    song_id uuid not null references public.songs (id) on delete cascade,
    position integer not null default 0 check (position >= 0),
    added_by uuid not null references public.profiles (id) on delete cascade,
    created_at timestamptz not null default now()
);

create index if not exists idx_queue_room_position
    on public.queue (room_id, position asc);

-- ---------------------------------------------------------------------------
-- 3. Row Level Security (RLS): only the two room members can read/write
-- ---------------------------------------------------------------------------
alter table public.songs enable row level security;
alter table public.queue enable row level security;

grant select, insert, update, delete on public.songs to authenticated;
grant select, insert, update, delete on public.queue to authenticated;

drop policy if exists "songs_select_room_members" on public.songs;
create policy "songs_select_room_members"
    on public.songs
    for select
    to authenticated
    using (public.is_room_member(room_id));

drop policy if exists "songs_insert_room_members" on public.songs;
create policy "songs_insert_room_members"
    on public.songs
    for insert
    to authenticated
    with check (
        public.is_room_member(room_id)
        and uploaded_by = auth.uid()
    );

drop policy if exists "songs_update_room_members" on public.songs;
create policy "songs_update_room_members"
    on public.songs
    for update
    to authenticated
    using (public.is_room_member(room_id))
    with check (public.is_room_member(room_id));

drop policy if exists "songs_delete_room_members" on public.songs;
create policy "songs_delete_room_members"
    on public.songs
    for delete
    to authenticated
    using (public.is_room_member(room_id));

drop policy if exists "queue_select_room_members" on public.queue;
create policy "queue_select_room_members"
    on public.queue
    for select
    to authenticated
    using (public.is_room_member(room_id));

drop policy if exists "queue_insert_room_members" on public.queue;
create policy "queue_insert_room_members"
    on public.queue
    for insert
    to authenticated
    with check (
        public.is_room_member(room_id)
        and added_by = auth.uid()
    );

drop policy if exists "queue_update_room_members" on public.queue;
create policy "queue_update_room_members"
    on public.queue
    for update
    to authenticated
    using (public.is_room_member(room_id))
    with check (public.is_room_member(room_id));

drop policy if exists "queue_delete_room_members" on public.queue;
create policy "queue_delete_room_members"
    on public.queue
    for delete
    to authenticated
    using (public.is_room_member(room_id));

-- ---------------------------------------------------------------------------
-- 4. RPC helpers: server_time_ms() & atomic reorder_queue()
-- ---------------------------------------------------------------------------
create or replace function public.server_time_ms()
returns bigint
language sql
stable
security definer
set search_path = public
as $$
    select (extract(epoch from clock_timestamp()) * 1000)::bigint;
$$;

create or replace function public.reorder_queue(p_room_id uuid, p_queue_ids uuid[])
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    idx integer;
    q_id uuid;
begin
    if auth.uid() is null then
        raise exception 'NOT_AUTHENTICATED';
    end if;

    if not public.is_room_member(p_room_id) then
        raise exception 'NOT_ROOM_MEMBER';
    end if;

    idx := 0;
    foreach q_id in array p_queue_ids loop
        update public.queue
        set position = idx
        where id = q_id
          and room_id = p_room_id;
        idx := idx + 1;
    end loop;
end;
$$;

revoke all on function public.server_time_ms() from public;
revoke all on function public.reorder_queue(uuid, uuid[]) from public;
grant execute on function public.server_time_ms() to authenticated;
grant execute on function public.reorder_queue(uuid, uuid[]) to authenticated;

-- ---------------------------------------------------------------------------
-- 5. Enable Supabase Realtime on songs & queue
-- ---------------------------------------------------------------------------
alter table public.songs replica identity full;
alter table public.queue replica identity full;

do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'songs'
    ) then
        alter publication supabase_realtime add table public.songs;
    end if;

    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'queue'
    ) then
        alter publication supabase_realtime add table public.queue;
    end if;
end;
$$;

-- ---------------------------------------------------------------------------
-- 6. Private Storage bucket "music" (room members only)
-- Object path format:
--   <room_id>/audio/<song_uuid>.<ext>
--   <room_id>/covers/<song_uuid>.jpg
-- ---------------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'music',
    'music',
    false,
    52428800, -- 50 MB
    array[
        'audio/mpeg',
        'audio/mp4',
        'audio/x-m4a',
        'audio/m4a',
        'audio/aac',
        'audio/wav',
        'audio/x-wav',
        'audio/flac',
        'audio/ogg',
        'image/jpeg',
        'image/png',
        'image/webp'
    ]
)
on conflict (id) do update set
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "music_select_room_members" on storage.objects;
create policy "music_select_room_members"
    on storage.objects
    for select
    to authenticated
    using (
        bucket_id = 'music'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
    );

drop policy if exists "music_insert_room_members" on storage.objects;
create policy "music_insert_room_members"
    on storage.objects
    for insert
    to authenticated
    with check (
        bucket_id = 'music'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
    );

drop policy if exists "music_update_room_members" on storage.objects;
create policy "music_update_room_members"
    on storage.objects
    for update
    to authenticated
    using (
        bucket_id = 'music'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
    )
    with check (
        bucket_id = 'music'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
    );

drop policy if exists "music_delete_room_members" on storage.objects;
create policy "music_delete_room_members"
    on storage.objects
    for delete
    to authenticated
    using (
        bucket_id = 'music'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
    );
