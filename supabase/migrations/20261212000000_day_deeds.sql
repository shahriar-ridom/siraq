-- Day deeds (code 8): deeds ticked on the Today card, such as the Eid prayer, takbir or Duha.
-- 40 Hasanah each, up to 4 a day. Mirrors DeedCategory.DAY_DEED in Deed.kt.
create or replace function public.day_xp(f smallint, d smallint, a smallint, m smallint, i smallint, deeds jsonb)
returns integer language plpgsql immutable as $$
declare
  -- code → (xp per unit, daily cap)
  rules constant jsonb := '{"1":[40,5],"2":[80,1],"3":[20,10],"4":[30,2],"5":[60,1],"6":[150,1],"7":[25,3],"8":[40,4]}';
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
