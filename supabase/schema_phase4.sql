-- MZS Phase 4: Real-Time Chat Schema, RLS, Realtime & Storage
-- Run this entire script in Supabase Dashboard -> SQL Editor -> New Query
-- (after running supabase/schema.sql and supabase/schema_phase3.sql).
-- This script is idempotent and safe to re-run.

-- ---------------------------------------------------------------------------
-- 1. Helper function for room membership RLS checks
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
-- 2. Tables: messages & message_reactions
-- ---------------------------------------------------------------------------
create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.rooms (id) on delete cascade,
    sender_id uuid not null references public.profiles (id) on delete cascade,
    type text not null check (type in ('text', 'image', 'voice')),
    content text not null default '',
    media_url text,
    reply_to uuid references public.messages (id) on delete set null,
    created_at timestamptz not null default now(),
    read_at timestamptz
);

create index if not exists idx_messages_room_created_at
    on public.messages (room_id, created_at desc);

create index if not exists idx_messages_unread
    on public.messages (room_id, sender_id)
    where read_at is null;

create table if not exists public.message_reactions (
    id uuid primary key default gen_random_uuid(),
    message_id uuid not null references public.messages (id) on delete cascade,
    user_id uuid not null references public.profiles (id) on delete cascade,
    emoji text not null check (char_length(btrim(emoji)) > 0 and char_length(emoji) <= 16),
    created_at timestamptz not null default now(),
    unique (message_id, user_id, emoji)
);

create index if not exists idx_message_reactions_message_id
    on public.message_reactions (message_id);

-- Prevent a room member from rewriting another member's message content/sender/room
-- while still allowing the recipient to update read_at.
create or replace function public.guard_message_update()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if new.room_id <> old.room_id
       or new.sender_id <> old.sender_id
       or new.type <> old.type
       or new.created_at <> old.created_at then
        raise exception 'IMMUTABLE_MESSAGE_FIELDS';
    end if;

    if old.sender_id <> auth.uid()
       and (new.content <> old.content
            or coalesce(new.media_url, '') <> coalesce(old.media_url, '')
            or new.reply_to is distinct from old.reply_to) then
        raise exception 'CANNOT_EDIT_PARTNER_MESSAGE';
    end if;

    return new;
end;
$$;

drop trigger if exists trg_guard_message_update on public.messages;
create trigger trg_guard_message_update
    before update on public.messages
    for each row execute function public.guard_message_update();

-- ---------------------------------------------------------------------------
-- 3. Row Level Security (RLS)
-- ---------------------------------------------------------------------------
alter table public.messages enable row level security;
alter table public.message_reactions enable row level security;

grant select, insert, update, delete on public.messages to authenticated;
grant select, insert, update, delete on public.message_reactions to authenticated;

-- messages policies: only the two members of the room can access messages
drop policy if exists "messages_select_room_members" on public.messages;
create policy "messages_select_room_members"
    on public.messages
    for select
    to authenticated
    using (public.is_room_member(room_id));

drop policy if exists "messages_insert_room_members" on public.messages;
create policy "messages_insert_room_members"
    on public.messages
    for insert
    to authenticated
    with check (
        public.is_room_member(room_id)
        and sender_id = auth.uid()
    );

drop policy if exists "messages_update_room_members" on public.messages;
create policy "messages_update_room_members"
    on public.messages
    for update
    to authenticated
    using (public.is_room_member(room_id))
    with check (public.is_room_member(room_id));

drop policy if exists "messages_delete_own" on public.messages;
create policy "messages_delete_own"
    on public.messages
    for delete
    to authenticated
    using (
        public.is_room_member(room_id)
        and sender_id = auth.uid()
    );

-- message_reactions policies: only the two members of the message's room
drop policy if exists "reactions_select_room_members" on public.message_reactions;
create policy "reactions_select_room_members"
    on public.message_reactions
    for select
    to authenticated
    using (
        exists (
            select 1
            from public.messages m
            where m.id = message_reactions.message_id
              and public.is_room_member(m.room_id)
        )
    );

drop policy if exists "reactions_insert_room_members" on public.message_reactions;
create policy "reactions_insert_room_members"
    on public.message_reactions
    for insert
    to authenticated
    with check (
        user_id = auth.uid()
        and exists (
            select 1
            from public.messages m
            where m.id = message_reactions.message_id
              and public.is_room_member(m.room_id)
        )
    );

drop policy if exists "reactions_update_own" on public.message_reactions;
create policy "reactions_update_own"
    on public.message_reactions
    for update
    to authenticated
    using (
        user_id = auth.uid()
        and exists (
            select 1
            from public.messages m
            where m.id = message_reactions.message_id
              and public.is_room_member(m.room_id)
        )
    )
    with check (
        user_id = auth.uid()
        and exists (
            select 1
            from public.messages m
            where m.id = message_reactions.message_id
              and public.is_room_member(m.room_id)
        )
    );

drop policy if exists "reactions_delete_own" on public.message_reactions;
create policy "reactions_delete_own"
    on public.message_reactions
    for delete
    to authenticated
    using (
        user_id = auth.uid()
        and exists (
            select 1
            from public.messages m
            where m.id = message_reactions.message_id
              and public.is_room_member(m.room_id)
        )
    );

-- ---------------------------------------------------------------------------
-- 4. Enable Supabase Realtime on messages & message_reactions
-- ---------------------------------------------------------------------------
alter table public.messages replica identity full;
alter table public.message_reactions replica identity full;

do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'messages'
    ) then
        alter publication supabase_realtime add table public.messages;
    end if;

    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'message_reactions'
    ) then
        alter publication supabase_realtime add table public.message_reactions;
    end if;
end;
$$;

-- ---------------------------------------------------------------------------
-- 5. Private Storage bucket "chat-media" (room members only)
-- Object path format: <room_id>/<sender_id>/<message_uuid>.<ext>
-- ---------------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'chat-media',
    'chat-media',
    false,
    15728640, -- 15 MB
    array['image/jpeg', 'image/png', 'image/webp', 'audio/mp4', 'audio/m4a', 'audio/aac', 'audio/mpeg']
)
on conflict (id) do update set
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "chat_media_select_room_members" on storage.objects;
create policy "chat_media_select_room_members"
    on storage.objects
    for select
    to authenticated
    using (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
    );

drop policy if exists "chat_media_insert_room_members" on storage.objects;
create policy "chat_media_insert_room_members"
    on storage.objects
    for insert
    to authenticated
    with check (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
        and (storage.foldername(name))[2] = auth.uid()::text
    );

drop policy if exists "chat_media_update_room_members" on storage.objects;
create policy "chat_media_update_room_members"
    on storage.objects
    for update
    to authenticated
    using (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
        and (storage.foldername(name))[2] = auth.uid()::text
    )
    with check (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
        and (storage.foldername(name))[2] = auth.uid()::text
    );

drop policy if exists "chat_media_delete_own" on storage.objects;
create policy "chat_media_delete_own"
    on storage.objects
    for delete
    to authenticated
    using (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$'
        and public.is_room_member(((storage.foldername(name))[1])::uuid)
        and (storage.foldername(name))[2] = auth.uid()::text
    );
