-- Company pins are for Goa only (Raj, Dec 11). Same box as geo.ts / Geo.kt.
-- Clear any pin outside the box first so the check can be added.
update public.companies
   set lat = null, lng = null
 where lat is not null
   and (lat not between 14.85 and 15.82 or lng not between 73.65 and 74.35);

alter table public.companies drop constraint if exists companies_pin_in_goa;
alter table public.companies
  add constraint companies_pin_in_goa
  check (lat is null or lng is null or (lat between 14.85 and 15.82 and lng between 73.65 and 74.35));
