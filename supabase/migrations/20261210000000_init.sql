-- Companies Raj visits, and the visits he plans each day.
create table public.companies (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    name text not null,
    customer_type text not null default 'Existing' check (customer_type in ('New', 'Existing')),
    contact_name text not null default '',
    designation text not null default '',
    consultant text not null default '',
    vtiger_account_id text,
    created_at timestamptz not null default now(),
    unique (user_id, name)
);
create index companies_user_id_idx on public.companies (user_id);

create table public.visits (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    plan_date date not null,
    seq int not null,
    company_id uuid references public.companies (id) on delete set null,
    company_name text not null,
    customer_type text not null default 'Existing' check (customer_type in ('New', 'Existing')),
    visit_stage text not null default '',
    meeting_time text not null default '',
    contact_name text not null default '',
    designation text not null default '',
    consultant text not null default '',
    -- Phase 2: filled when the visit is created as an Event in Vtiger
    crm_event_id text,
    crm_synced_at timestamptz,
    created_at timestamptz not null default now()
);
create index visits_user_date_idx on public.visits (user_id, plan_date);
create index visits_company_id_idx on public.visits (company_id);

alter table public.companies enable row level security;
alter table public.visits enable row level security;

create policy "own companies" on public.companies for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "own visits" on public.visits for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
