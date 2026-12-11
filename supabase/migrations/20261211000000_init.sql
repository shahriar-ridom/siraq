-- Wakt: squads, leaderboards and nudges.
-- Clients send raw prayer statuses and deed quantities; XP, levels and profile totals are
-- recomputed here so a modified client cannot inflate its leaderboard position.

create extension if not exists pgcrypto;

-- ───────────────────────── Tables ─────────────────────────

create table public.profiles (
  id                    uuid primary key references auth.users (id) on delete cascade,
  display_name          text not null default 'Friend' check (char_length(btrim(display_name)) between 1 and 40),
  lifetime_xp           integer not null default 0,
  season_id             integer not null default 0,
  season_xp             integer not null default 0,
  strict_fard_streak    integer not null default 0 check (strict_fard_streak >= 0),
  active_ibadah_streak  integer not null default 0 check (active_ibadah_streak >= 0),
  updated_at            timestamptz not null default now()
);

-- One row per user per day. Status codes: 0 none, 1 prayed, 2 on time / jama'ah.
-- deeds: {"<category code>": quantity}, codes match DeedCategory on the client.
create table public.daily_logs (
  user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  day         date not null,
  season_id   integer not null,
  fajr        smallint not null default 0 check (fajr between 0 and 2),
  dhuhr       smallint not null default 0 check (dhuhr between 0 and 2),
  asr         smallint not null default 0 check (asr between 0 and 2),
  maghrib     smallint not null default 0 check (maghrib between 0 and 2),
  isha        smallint not null default 0 check (isha between 0 and 2),
  excused     boolean not null default false,
  deeds       jsonb not null default '{}'::jsonb check (jsonb_typeof(deeds) = 'object'),
  total_xp    integer not null default 0,
  level       smallint not null default 0,
  updated_at  timestamptz not null default now(),
  primary key (user_id, day)
);

create table public.squads (
  id           uuid primary key default gen_random_uuid(),
  name         text not null check (char_length(btrim(name)) between 1 and 40),
  invite_code  text not null unique default upper(encode(gen_random_bytes(4), 'hex')),
  owner_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  goal_kind    text not null default 'fajr_week' check (goal_kind in ('fajr_week', 'quran_pages')),
  goal_target  integer not null default 300 check (goal_target > 0),
  created_at   timestamptz not null default now()
);

create table public.squad_members (
  squad_id   uuid not null references public.squads (id) on delete cascade,
  user_id    uuid not null references auth.users (id) on delete cascade,
  joined_at  timestamptz not null default now(),
  primary key (squad_id, user_id)
);
create index squad_members_user_idx on public.squad_members (user_id);

-- A respectful reminder for one wakt. The unique key is the rate limit: once per wakt per pair.
create table public.nudges (
  id          bigint generated always as identity primary key,
  squad_id    uuid not null references public.squads (id) on delete cascade,
  from_user   uuid not null default auth.uid() references auth.users (id) on delete cascade,
  to_user     uuid not null references auth.users (id) on delete cascade,
  wakt_key    text not null check (wakt_key ~ '^[0-9]+:(FAJR|DHUHR|ASR|MAGHRIB|ISHA)$'),
  created_at  timestamptz not null default now(),
  seen_at     timestamptz,
  unique (from_user, to_user, wakt_key),
  check (from_user <> to_user)
);
create index nudges_inbox_idx on public.nudges (to_user) where seen_at is null;

-- ───────────────────────── XP rules (mirror of XpEngine.kt) ─────────────────────────

create or replace function public.fard_xp(status smallint) returns integer
language sql immutable as $$
  select case status when 1 then 100 when 2 then 150 else 0 end
$$;

create or replace function public.day_xp(f smallint, d smallint, a smallint, m smallint, i smallint, deeds jsonb)
returns integer language plpgsql immutable as $$
declare
  -- code → (xp per unit, daily cap)
  rules constant jsonb := '{"1":[40,5],"2":[80,1],"3":[20,10],"4":[30,2],"5":[60,1],"6":[150,1],"7":[25,3]}';
  fard integer := public.fard_xp(f) + public.fard_xp(d) + public.fard_xp(a) + public.fard_xp(m) + public.fard_xp(i);
  deed_base integer := 0;
  k text;
  qty integer;
begin
  for k in select jsonb_object_keys(rules) loop
    qty := greatest(coalesce((deeds ->> k)::integer, 0), 0);
    deed_base := deed_base + least(qty, (rules -> k ->> 1)::integer) * (rules -> k ->> 0)::integer;
  end loop;
  if f > 0 and d > 0 and a > 0 and m > 0 and i > 0 then
    deed_base := deed_base * 3 / 2;  -- 1.5x, integer like the client
  end if;
  return fard + deed_base;
end $$;

create or replace function public.day_level(f smallint, d smallint, a smallint, m smallint, i smallint, deeds jsonb)
returns smallint language sql immutable as $$
  with c as (
    select (f > 0)::int + (d > 0)::int + (a > 0)::int + (m > 0)::int + (i > 0)::int as prayed,
           (f = 2 and d = 2 and a = 2 and m = 2 and i = 2) as all_on_time,
           exists (select 1 from jsonb_each_text(deeds) e where e.value::integer > 0) as has_deeds
  )
  select (case when prayed = 0 then 0 when prayed <= 2 then 1 when prayed <= 4 then 2
               when all_on_time and has_deeds then 4 else 3 end)::smallint
  from c
$$;

-- ───────────────────────── Triggers ─────────────────────────

create or replace function public.daily_logs_compute() returns trigger
language plpgsql as $$
begin
  if new.day > current_date + 1 then
    raise exception 'cannot log a future day (%)', new.day using errcode = '22023';
  end if;
  new.total_xp := public.day_xp(new.fajr, new.dhuhr, new.asr, new.maghrib, new.isha, new.deeds);
  new.level := public.day_level(new.fajr, new.dhuhr, new.asr, new.maghrib, new.isha, new.deeds);
  new.updated_at := now();
  return new;
end $$;

create trigger daily_logs_compute before insert or update on public.daily_logs
  for each row execute function public.daily_logs_compute();

-- Profile XP is always a sum of the server-computed day rows.
create or replace function public.refresh_profile_xp() returns trigger
language plpgsql security definer set search_path = public as $$
declare
  uid uuid := coalesce(new.user_id, old.user_id);
  latest integer;
begin
  select max(season_id) into latest from public.daily_logs where user_id = uid;
  update public.profiles p set
    lifetime_xp = coalesce((select sum(total_xp) from public.daily_logs where user_id = uid), 0),
    season_id   = coalesce(latest, 0),
    season_xp   = coalesce((select sum(total_xp) from public.daily_logs where user_id = uid and season_id = latest), 0),
    updated_at  = now()
  where p.id = uid;
  return null;
end $$;

create trigger daily_logs_profile after insert or update or delete on public.daily_logs
  for each row execute function public.refresh_profile_xp();

create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into public.profiles (id) values (new.id) on conflict do nothing;
  return new;
end $$;

create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

create or replace function public.enforce_squad_size() returns trigger
language plpgsql as $$
begin
  if (select count(*) from public.squad_members where squad_id = new.squad_id) >= 15 then
    raise exception 'squad is full' using errcode = 'P0001';
  end if;
  return new;
end $$;

create trigger squad_members_size before insert on public.squad_members
  for each row execute function public.enforce_squad_size();

-- ───────────────────────── Membership helpers ─────────────────────────
-- security definer so policies can consult membership without recursing into RLS.

create or replace function public.is_squad_member(p_squad uuid, p_user uuid default auth.uid())
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.squad_members where squad_id = p_squad and user_id = p_user)
$$;

create or replace function public.shares_squad(p_other uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (
    select 1 from public.squad_members a
    join public.squad_members b on a.squad_id = b.squad_id
    where a.user_id = auth.uid() and b.user_id = p_other
  )
$$;

-- ───────────────────────── RPCs ─────────────────────────

create or replace function public.create_squad(p_name text, p_goal_kind text default 'fajr_week', p_goal_target integer default 300)
returns public.squads language plpgsql security definer set search_path = public as $$
declare s public.squads;
begin
  if auth.uid() is null then raise exception 'not signed in' using errcode = '42501'; end if;
  if (select count(*) from public.squad_members where user_id = auth.uid()) >= 10 then
    raise exception 'you can be in at most 10 squads' using errcode = 'P0001';
  end if;
  insert into public.squads (name, owner_id, goal_kind, goal_target)
    values (btrim(p_name), auth.uid(), p_goal_kind, p_goal_target) returning * into s;
  insert into public.squad_members (squad_id, user_id) values (s.id, auth.uid());
  return s;
end $$;

-- Invite codes are the only way in: squads aren't listable by non-members.
create or replace function public.join_squad(p_code text)
returns public.squads language plpgsql security definer set search_path = public as $$
declare s public.squads;
begin
  if auth.uid() is null then raise exception 'not signed in' using errcode = '42501'; end if;
  select * into s from public.squads where invite_code = upper(btrim(p_code));
  if not found then raise exception 'invalid invite code' using errcode = 'P0002'; end if;
  insert into public.squad_members (squad_id, user_id) values (s.id, auth.uid()) on conflict do nothing;
  return s;
end $$;

-- ───────────────────────── Row level security ─────────────────────────

alter table public.profiles      enable row level security;
alter table public.daily_logs    enable row level security;
alter table public.squads        enable row level security;
alter table public.squad_members enable row level security;
alter table public.nudges        enable row level security;

create policy "profiles: self and squadmates" on public.profiles for select to authenticated
  using (id = auth.uid() or public.shares_squad(id));
create policy "profiles: update self" on public.profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

-- Squadmates see only the last week (the 7-day strip); full history stays private.
create policy "logs: own" on public.daily_logs for select to authenticated
  using (user_id = auth.uid());
create policy "logs: squadmates last 7 days" on public.daily_logs for select to authenticated
  using (day >= current_date - 7 and public.shares_squad(user_id));
create policy "logs: insert own" on public.daily_logs for insert to authenticated
  with check (user_id = auth.uid());
create policy "logs: update own" on public.daily_logs for update to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());

create policy "squads: members read" on public.squads for select to authenticated
  using (public.is_squad_member(id));
create policy "squads: owner edits" on public.squads for update to authenticated
  using (owner_id = auth.uid()) with check (owner_id = auth.uid());
create policy "squads: owner deletes" on public.squads for delete to authenticated
  using (owner_id = auth.uid());

create policy "members: read own squads" on public.squad_members for select to authenticated
  using (public.is_squad_member(squad_id));
create policy "members: leave" on public.squad_members for delete to authenticated
  using (user_id = auth.uid());

create policy "nudges: sender or recipient" on public.nudges for select to authenticated
  using (to_user = auth.uid() or from_user = auth.uid());
create policy "nudges: send to squadmate" on public.nudges for insert to authenticated
  with check (from_user = auth.uid() and public.is_squad_member(squad_id) and public.is_squad_member(squad_id, to_user));
create policy "nudges: recipient marks seen" on public.nudges for update to authenticated
  using (to_user = auth.uid()) with check (to_user = auth.uid());

-- Column privileges: XP and computed fields are never client-writable.
revoke insert, update on public.profiles from anon, authenticated;
grant update (display_name, strict_fard_streak, active_ibadah_streak) on public.profiles to authenticated;
revoke insert, update on public.nudges from anon, authenticated;
grant insert (squad_id, to_user, wakt_key) on public.nudges to authenticated;
grant update (seen_at) on public.nudges to authenticated;
revoke insert, update, delete on public.squads from anon, authenticated;
grant update (name, goal_kind, goal_target) on public.squads to authenticated;
grant delete on public.squads to authenticated;
revoke insert, update on public.squad_members from anon, authenticated;
revoke all on public.daily_logs from anon;
revoke all on public.profiles, public.squads, public.squad_members, public.nudges from anon;
revoke execute on function public.create_squad, public.join_squad from anon, public;
grant execute on function public.create_squad, public.join_squad to authenticated;
