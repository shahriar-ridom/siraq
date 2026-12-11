-- Run with: supabase/tests/run_local.sh   (plain Postgres in Docker + supabase_stub.sql)
\set ON_ERROR_STOP 1
insert into auth.users values
  ('00000000-0000-0000-0000-00000000000a'), ('00000000-0000-0000-0000-00000000000b'),
  ('00000000-0000-0000-0000-00000000000c');

create function pg_temp.as_user(u text) returns void language plpgsql as $$
begin perform set_config('request.jwt.claim.sub', u, false); end $$;
create function pg_temp.expect_error(stmt text, needle text) returns void language plpgsql as $$
begin
  begin execute stmt; exception when others then
    if position(needle in sqlerrm) > 0 or position(needle in sqlstate) > 0 then return; end if;
    raise exception 'expected error containing "%", got: % (%)', needle, sqlerrm, sqlstate;
  end;
  raise exception 'expected error containing "%", but statement succeeded: %', needle, stmt;
end $$;
grant execute on all functions in schema pg_temp to authenticated;

set role authenticated;

-- A: profile exists via trigger, logs a perfect day with capped deeds
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
insert into daily_logs (day, season_id, fajr, dhuhr, asr, maghrib, isha, deeds)
  values (current_date, 17377, 2, 2, 2, 2, 2, '{"3": 30, "5": 4}');
do $$ begin
  -- 750 fard + (10 pages*20 + 1 sadaqah*60) * 1.5 = 750 + 390
  if (select total_xp from daily_logs where day = current_date) <> 1140 then raise exception 'xp wrong: %', (select total_xp from daily_logs); end if;
  if (select level from daily_logs where day = current_date) <> 4 then raise exception 'level wrong'; end if;
  if (select lifetime_xp from profiles where id = auth.uid()) <> 1140 then raise exception 'profile xp not refreshed'; end if;
end $$;

-- A cannot forge XP, and cannot log the far future
update daily_logs set total_xp = 999999 where day = current_date;
do $$ begin if (select total_xp from daily_logs where day = current_date) <> 1140 then raise exception 'total_xp was writable'; end if; end $$;
select pg_temp.expect_error($q$ update profiles set lifetime_xp = 1 $q$, 'permission denied');
select pg_temp.expect_error($q$ insert into daily_logs (day, season_id) values (current_date + 5, 1) $q$, 'future');
update profiles set display_name = 'Aisha', strict_fard_streak = 3;

-- A creates a squad; B cannot see it until joining with the code
create temp table ctx as select * from create_squad('Masjid Friends');
grant select on ctx to authenticated;
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
do $$ begin if exists (select 1 from squads) then raise exception 'non-member can see squad'; end if; end $$;
do $$ begin if exists (select 1 from daily_logs) then raise exception 'B sees A logs before joining'; end if; end $$;
do $$ begin if (select count(*) from profiles) <> 1 then raise exception 'B sees other profiles'; end if; end $$;
select pg_temp.expect_error($q$ select join_squad('NOPE00') $q$, 'invalid invite code');
select join_squad(lower((select invite_code from ctx)));
insert into daily_logs (day, season_id, fajr) values (current_date - 20, 17376, 1), (current_date, 17377, 1);

-- B now sees A (profile + last 7 days only), and A sees B's recent day but not day-20
do $$ begin
  if (select count(*) from profiles) <> 2 then raise exception 'B should see A profile'; end if;
  if (select display_name from profiles where id = '00000000-0000-0000-0000-00000000000a') <> 'Aisha' then raise exception 'name'; end if;
  if (select count(*) from squad_members) <> 2 then raise exception 'members'; end if;
end $$;
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
do $$ begin
  if (select count(*) from daily_logs where user_id = '00000000-0000-0000-0000-00000000000b') <> 1 then raise exception 'A should see exactly B''s recent day'; end if;
end $$;
-- RLS filters other users' rows out of UPDATE entirely: zero rows change.
do $$ declare n int; begin
  update daily_logs set fajr = 2 where user_id = '00000000-0000-0000-0000-00000000000b';
  get diagnostics n = row_count;
  if n <> 0 then raise exception 'A modified B''s log'; end if;
end $$;

-- Nudges: once per wakt per pair; C (outsider) can neither nudge nor be nudged
insert into nudges (squad_id, to_user, wakt_key) select id, '00000000-0000-0000-0000-00000000000b', '20798:ASR' from ctx;
select pg_temp.expect_error($q$ insert into nudges (squad_id, to_user, wakt_key) select id, '00000000-0000-0000-0000-00000000000b', '20798:ASR' from ctx $q$, 'duplicate');
select pg_temp.expect_error($q$ insert into nudges (squad_id, to_user, wakt_key) select id, '00000000-0000-0000-0000-00000000000c', '20798:ASR' from ctx $q$, 'row-level security');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000c');
select pg_temp.expect_error($q$ insert into nudges (squad_id, to_user, wakt_key) select id, '00000000-0000-0000-0000-00000000000a', '20798:ASR' from ctx $q$, 'row-level security');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
do $$ begin if (select count(*) from nudges where seen_at is null) <> 1 then raise exception 'B inbox'; end if; end $$;
update nudges set seen_at = now();
do $$ begin if (select count(*) from nudges where seen_at is null) <> 0 then raise exception 'mark seen'; end if; end $$;

-- B leaves; A's data disappears from B's view again
delete from squad_members where user_id = auth.uid();
do $$ begin if exists (select 1 from squads) or (select count(*) from profiles) <> 1 then raise exception 'leave did not revoke access'; end if; end $$;

reset role;
-- Size cap: 15 members
do $$
declare sid uuid := (select id from ctx);
begin
  for n in 1..14 loop
    insert into auth.users values (gen_random_uuid());
  end loop;
  insert into squad_members (squad_id, user_id) select sid, id from auth.users
    where id not in (select user_id from squad_members where squad_id = sid) limit 14;
  begin
    insert into auth.users values ('00000000-0000-0000-0000-0000000000ff');
    insert into squad_members values (sid, '00000000-0000-0000-0000-0000000000ff');
    raise exception 'size cap not enforced';
  exception when others then
    if sqlerrm <> 'squad is full' then raise; end if;
  end;
end $$;
select 'ALL RLS TESTS PASSED' as result;
