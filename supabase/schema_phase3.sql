-- MZS Phase 3: Profile Last Seen & Avatars Storage Bucket
-- Run this entire script in Supabase Dashboard -> SQL Editor -> New Query
-- (after running supabase/schema.sql from Phase 2).
-- This script is idempotent and safe to re-run.

-- ---------------------------------------------------------------------------
-- 1. Add last_seen column to public.profiles
-- ---------------------------------------------------------------------------
alter table public.profiles
    add column if not exists last_seen timestamptz;

-- RPC to let the authenticated user update only their own last_seen timestamp
create or replace function public.touch_last_seen()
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

    update public.profiles
    set last_seen = now()
    where id = caller_id;
end;
$$;

revoke all on function public.touch_last_seen() from public;
grant execute on function public.touch_last_seen() to authenticated;

-- ---------------------------------------------------------------------------
-- 2. Create public "avatars" Storage bucket (5 MB limit, image MIME types)
-- ---------------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'avatars',
    'avatars',
    true,
    5242880,
    array['image/jpeg', 'image/png', 'image/webp']
)
on conflict (id) do update set
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

-- ---------------------------------------------------------------------------
-- 3. Storage RLS Policies on storage.objects for bucket "avatars"
-- Each user stores files under their own UID folder: <auth.uid()>/avatar.jpg
-- Both INSERT and UPDATE policies are required for upsert = true.
-- ---------------------------------------------------------------------------
drop policy if exists "avatars_public_read" on storage.objects;
create policy "avatars_public_read"
    on storage.objects
    for select
    using (bucket_id = 'avatars');

drop policy if exists "avatars_user_insert_own" on storage.objects;
create policy "avatars_user_insert_own"
    on storage.objects
    for insert
    to authenticated
    with check (
        bucket_id = 'avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "avatars_user_update_own" on storage.objects;
create policy "avatars_user_update_own"
    on storage.objects
    for update
    to authenticated
    using (
        bucket_id = 'avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    )
    with check (
        bucket_id = 'avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "avatars_user_delete_own" on storage.objects;
create policy "avatars_user_delete_own"
    on storage.objects
    for delete
    to authenticated
    using (
        bucket_id = 'avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    );
