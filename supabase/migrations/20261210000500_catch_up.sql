-- Catch-up: columns and the profile table that were added in the dashboard without a migration file.
-- They already exist in production, so running this there changes nothing. It lets a new database be
-- rebuilt from these files alone. (Named to run before the later migrations that use these.)

-- Key account sheet fields on companies
alter table public.companies add column if not exists industry text not null default '';
alter table public.companies add column if not exists sub_industry text not null default '';
alter table public.companies add column if not exists annual_revenue bigint;
alter table public.companies add column if not exists employees integer;
alter table public.companies add column if not exists cin text not null default '';
alter table public.companies add column if not exists gstin text not null default '';
alter table public.companies add column if not exists sr integer;
alter table public.companies add column if not exists month_plan text not null default '';

-- Sheet settings, one row per user
create table if not exists public.profile (
    user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
    emp_id text not null default '',
    owner_name text not null default '',
    quarter text not null default ''
);
alter table public.profile enable row level security;
do $$
begin
    if not exists (select 1 from pg_policies where schemaname = 'public' and tablename = 'profile') then
        create policy "own profile" on public.profile for all to authenticated
            using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
    end if;
end $$;
