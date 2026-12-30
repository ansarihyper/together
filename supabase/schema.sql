-- MZS Phase 2: Authentication & Partner Pairing Schema
-- Run this entire script in the Supabase Dashboard -> SQL Editor -> New Query.
-- This script is idempotent and safe to re-run.

-- ---------------------------------------------------------------------------
-- 1. Extensions
-- ---------------------------------------------------------------------------
create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- 2. Tables
-- ---------------------------------------------------------------------------
create table if not exists public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    display_name text not null default '',
    avatar_url text,
    created_at timestamptz not null default now()
);

create table if not exists public.rooms (
    id uuid primary key default gen_random_uuid(),
    code text not null unique check (code ~ '^[0-9]{6}$'),
    owner_id uuid not null unique references public.profiles (id) on delete cascade,
    partner_id uuid unique references public.profiles (id) on delete set null,
    created_at timestamptz not null default now(),
    constraint rooms_distinct_members check (partner_id is null or partner_id <> owner_id)
);

-- Indexes for fast partner lookups & RLS checks
create index if not exists idx_rooms_owner_id on public.rooms (owner_id);
create index if not exists idx_rooms_partner_id on public.rooms (partner_id);

-- ---------------------------------------------------------------------------
-- 3. Auto-create profile row on signup
-- ---------------------------------------------------------------------------
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    derived_name text;
begin
    derived_name := coalesce(
        nullif(btrim(new.raw_user_meta_data ->> 'display_name'), ''),
        nullif(split_part(coalesce(new.email, ''), '@', 1), ''),
        'User'
    );

    insert into public.profiles (id, display_name, avatar_url)
    values (
        new.id,
        derived_name,
        nullif(btrim(new.raw_user_meta_data ->> 'avatar_url'), '')
    )
    on conflict (id) do nothing;

    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_user();

-- Backfill any auth users created before this trigger was installed
insert into public.profiles (id, display_name, avatar_url)
select
    u.id,
    coalesce(
        nullif(btrim(u.raw_user_meta_data ->> 'display_name'), ''),
        nullif(split_part(coalesce(u.email, ''), '@', 1), ''),
        'User'
    ),
    nullif(btrim(u.raw_user_meta_data ->> 'avatar_url'), '')
from auth.users u
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- 4. Row Level Security (RLS)
-- ---------------------------------------------------------------------------
alter table public.profiles enable row level security;
alter table public.rooms enable row level security;

-- Grants for signed-in users
grant usage on schema public to authenticated;
grant select, update on public.profiles to authenticated;
grant select, insert, update, delete on public.rooms to authenticated;

-- Profiles: users can read their own profile and their paired partner's profile
drop policy if exists "profiles_select_self_or_partner" on public.profiles;
create policy "profiles_select_self_or_partner"
    on public.profiles
    for select
    to authenticated
    using (
        id = auth.uid()
        or exists (
            select 1
            from public.rooms r
            where (r.owner_id = auth.uid() and r.partner_id = profiles.id)
               or (r.partner_id = auth.uid() and r.owner_id = profiles.id)
        )
    );

-- Profiles: users can update only their own profile
drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own"
    on public.profiles
    for update
    to authenticated
    using (id = auth.uid())
    with check (id = auth.uid());

-- Rooms: only the two members of a room can read it
drop policy if exists "rooms_select_members" on public.rooms;
create policy "rooms_select_members"
    on public.rooms
    for select
    to authenticated
    using (auth.uid() = owner_id or auth.uid() = partner_id);

-- Rooms: authenticated user may create a room only as its owner with no partner yet
drop policy if exists "rooms_insert_owner" on public.rooms;
create policy "rooms_insert_owner"
    on public.rooms
    for insert
    to authenticated
    with check (auth.uid() = owner_id and partner_id is null);

-- Rooms: only the two members of a room can update it
drop policy if exists "rooms_update_members" on public.rooms;
create policy "rooms_update_members"
    on public.rooms
    for update
    to authenticated
    using (auth.uid() = owner_id or auth.uid() = partner_id)
    with check (auth.uid() = owner_id or auth.uid() = partner_id);

-- Rooms: only the two members of a room can delete (unpair) it
drop policy if exists "rooms_delete_members" on public.rooms;
create policy "rooms_delete_members"
    on public.rooms
    for delete
    to authenticated
    using (auth.uid() = owner_id or auth.uid() = partner_id);

-- ---------------------------------------------------------------------------
-- 5. Atomic Pairing RPC Functions
-- Using SECURITY DEFINER RPCs lets a joining user match a 6-digit code
-- atomically without exposing room rows or codes via broad SELECT RLS.
-- ---------------------------------------------------------------------------
create or replace function public.create_room()
returns public.rooms
language plpgsql
security definer
set search_path = public
as $$
declare
    caller_id uuid := auth.uid();
    new_code text;
    created_room public.rooms;
    attempt int := 0;
begin
    if caller_id is null then
        raise exception 'NOT_AUTHENTICATED';
    end if;

    -- Ensure profile row exists even if an older user somehow missed the trigger
    if not exists (select 1 from public.profiles where id = caller_id) then
        raise exception 'PROFILE_NOT_FOUND';
    end if;

    if exists (
        select 1 from public.rooms
        where owner_id = caller_id or partner_id = caller_id
    ) then
        raise exception 'ALREADY_IN_ROOM';
    end if;

    loop
        attempt := attempt + 1;
        new_code := lpad(floor(random() * 1000000)::int::text, 6, '0');

        begin
            insert into public.rooms (code, owner_id)
            values (new_code, caller_id)
            returning * into created_room;
            return created_room;
        exception
            when unique_violation then
                if attempt >= 10 then
                    raise exception 'CODE_GENERATION_FAILED';
                end if;
        end;
    end loop;
end;
$$;

create or replace function public.join_room_by_code(room_code text)
returns public.rooms
language plpgsql
security definer
set search_path = public
as $$
declare
    caller_id uuid := auth.uid();
    normalized_code text := btrim(coalesce(room_code, ''));
    target_room public.rooms;
begin
    if caller_id is null then
        raise exception 'NOT_AUTHENTICATED';
    end if;

    if normalized_code !~ '^[0-9]{6}$' then
        raise exception 'INVALID_CODE';
    end if;

    if exists (
        select 1 from public.rooms
        where owner_id = caller_id or partner_id = caller_id
    ) then
        raise exception 'ALREADY_IN_ROOM';
    end if;

    select * into target_room
    from public.rooms
    where code = normalized_code
    for update;

    if not found then
        raise exception 'ROOM_NOT_FOUND';
    end if;

    if target_room.owner_id = caller_id then
        raise exception 'CANNOT_JOIN_OWN_ROOM';
    end if;

    if target_room.partner_id is not null then
        raise exception 'ROOM_FULL';
    end if;

    update public.rooms
    set partner_id = caller_id
    where id = target_room.id
    returning * into target_room;

    return target_room;
end;
$$;

create or replace function public.unpair_room()
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    caller_id uuid := auth.uid();
begin
    if caller_id is null then
        raise exception 'NOT_AUTHENTICATED';
    end if;

    delete from public.rooms
    where owner_id = caller_id or partner_id = caller_id;
end;
$$;

revoke all on function public.create_room() from public;
revoke all on function public.join_room_by_code(text) from public;
revoke all on function public.unpair_room() from public;

grant execute on function public.create_room() to authenticated;
grant execute on function public.join_room_by_code(text) to authenticated;
grant execute on function public.unpair_room() to authenticated;

-- ---------------------------------------------------------------------------
-- 6. Supabase Realtime
-- Enables Postgres Changes (UPDATE/DELETE) on public.rooms so the creator's
-- Pair screen automatically flips to "Connected" when a partner joins, and
-- unpairing propagates cleanly to the other member.
-- ---------------------------------------------------------------------------
alter table public.rooms replica identity full;

do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'rooms'
    ) then
        alter publication supabase_realtime add table public.rooms;
    end if;
end;
$$;
