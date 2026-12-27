-- DailyKhata cloud backup isolation.
-- Apply this migration in the Supabase project connected to DailyKhata.
-- The Android client uses the authenticated user's UUID as user_id.
create table if not exists public.user_backups (
    user_id uuid primary key references auth.users(id) on delete cascade,
    payload jsonb not null,
    device_updated_at timestamptz not null default now()
);

alter table public.user_backups enable row level security;
alter table public.user_backups force row level security;

revoke all on table public.user_backups from anon, public;
grant select, insert, update, delete on table public.user_backups to authenticated;

drop policy if exists "DailyKhata users can read own backup" on public.user_backups;
create policy "DailyKhata users can read own backup"
    on public.user_backups for select to authenticated
    using (auth.uid() = user_id);

drop policy if exists "DailyKhata users can create own backup" on public.user_backups;
create policy "DailyKhata users can create own backup"
    on public.user_backups for insert to authenticated
    with check (auth.uid() = user_id);

drop policy if exists "DailyKhata users can update own backup" on public.user_backups;
create policy "DailyKhata users can update own backup"
    on public.user_backups for update to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "DailyKhata users can delete own backup" on public.user_backups;
create policy "DailyKhata users can delete own backup"
    on public.user_backups for delete to authenticated
    using (auth.uid() = user_id);
