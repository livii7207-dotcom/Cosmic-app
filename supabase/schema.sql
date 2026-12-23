-- Cosmic account server schema.
-- Paste this whole file into Supabase dashboard -> SQL Editor -> Run.
-- Safe to run again: everything is "if not exists" / drop-policy-first.
--
-- Row-level security is ON for every table: a signed-in account can
-- only read/write its own rows. The publishable key in the app is
-- safe to ship because RLS, not the key, protects the data.
-- Never put the service-role/secret key in the app or chat.

create extension if not exists pgcrypto;

-- One row per Cosmic account.
create table if not exists public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    display_name text not null default '',
    email text not null default '',
    terms_version int not null default 0,
    terms_accepted_at_ms bigint not null default 0,
    updated_at timestamptz not null default now()
);
alter table public.profiles add column if not exists terms_version int not null default 0;
alter table public.profiles add column if not exists terms_accepted_at_ms bigint not null default 0;

-- Garage vehicles synced from the phone (local_id = id on the phone).
create table if not exists public.garage_vehicles (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    local_id text not null,
    nickname text not null default '',
    vin text not null default '',
    year text not null default '',
    car_description text not null default '',
    last_dtc_count int not null default -1,
    last_battery_volts double precision,
    last_incomplete_readiness int not null default -1,
    last_checked_at bigint not null default 0,
    updated_at timestamptz not null default now(),
    unique (user_id, local_id)
);

-- Saved scan / VIN reports synced from the phone.
create table if not exists public.scan_reports (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    local_id text not null,
    created_at_ms bigint not null default 0,
    vin text not null default '',
    vehicle_label text not null default '',
    codes jsonb not null default '[]'::jsonb,
    codes_read boolean not null default true,
    summary text not null default '',
    updated_at timestamptz not null default now(),
    unique (user_id, local_id)
);

alter table public.profiles enable row level security;
alter table public.garage_vehicles enable row level security;
alter table public.scan_reports enable row level security;

-- profiles: only your own row.
drop policy if exists "profiles select own" on public.profiles;
create policy "profiles select own" on public.profiles
    for select using (auth.uid() = id);
drop policy if exists "profiles insert own" on public.profiles;
create policy "profiles insert own" on public.profiles
    for insert with check (auth.uid() = id);
drop policy if exists "profiles update own" on public.profiles;
create policy "profiles update own" on public.profiles
    for update using (auth.uid() = id) with check (auth.uid() = id);
drop policy if exists "profiles delete own" on public.profiles;
create policy "profiles delete own" on public.profiles
    for delete using (auth.uid() = id);

-- garage_vehicles: only your own rows.
drop policy if exists "garage select own" on public.garage_vehicles;
create policy "garage select own" on public.garage_vehicles
    for select using (auth.uid() = user_id);
drop policy if exists "garage insert own" on public.garage_vehicles;
create policy "garage insert own" on public.garage_vehicles
    for insert with check (auth.uid() = user_id);
drop policy if exists "garage update own" on public.garage_vehicles;
create policy "garage update own" on public.garage_vehicles
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "garage delete own" on public.garage_vehicles;
create policy "garage delete own" on public.garage_vehicles
    for delete using (auth.uid() = user_id);

-- scan_reports: only your own rows.
drop policy if exists "reports select own" on public.scan_reports;
create policy "reports select own" on public.scan_reports
    for select using (auth.uid() = user_id);
drop policy if exists "reports insert own" on public.scan_reports;
create policy "reports insert own" on public.scan_reports
    for insert with check (auth.uid() = user_id);
drop policy if exists "reports update own" on public.scan_reports;
create policy "reports update own" on public.scan_reports
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "reports delete own" on public.scan_reports;
create policy "reports delete own" on public.scan_reports
    for delete using (auth.uid() = user_id);

-- Auto-create a profile row when an account is created.
create or replace function public.handle_new_cosmic_user()
returns trigger
language plpgsql
security definer set search_path = public
as $$
begin
    insert into public.profiles (id, display_name, email)
    values (
        new.id,
        coalesce(new.raw_user_meta_data ->> 'full_name', new.raw_user_meta_data ->> 'name', ''),
        coalesce(new.email, '')
    )
    on conflict (id) do nothing;
    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_cosmic_user();
