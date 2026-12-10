-- Contacts per company (imported from Vtiger; data itself is not stored in this repo)
create table if not exists public.contacts (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    company_id uuid references public.companies (id) on delete cascade,
    name text not null,
    designation text not null default '',
    phone text not null default '',
    email text not null default '',
    vtiger_contact_id text,
    created_at timestamptz not null default now(),
    unique (user_id, vtiger_contact_id)
);
create index if not exists contacts_user_id_idx on public.contacts (user_id);
create index if not exists contacts_company_id_idx on public.contacts (company_id);
alter table public.contacts enable row level security;
drop policy if exists "own contacts" on public.contacts;
create policy "own contacts" on public.contacts for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);


alter table public.companies add column if not exists crm_account_no text;
