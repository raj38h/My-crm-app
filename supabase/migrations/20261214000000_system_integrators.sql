-- System integrators (SIs): partners Raj meets and mails. Kept apart from customers:
-- not in companies/contacts, not in Raw Data, events, the CRM run, the Excel exports or the Assistant.

-- One row per SI contact person (the same SI company can appear on several rows).
create table if not exists public.system_integrators (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    company text not null,
    contact_name text not null default '',
    designation text not null default '',
    phone text not null default '',
    email text not null default '',
    city text not null default '',
    -- What they do, e.g. "CCTV installs for hotels"
    focus text not null default '',
    status text not null default 'New'
        check (status in ('New', 'Contacted', 'Met', 'Working together', 'Not interested')),
    next_follow_up date,
    notes text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
create index if not exists system_integrators_user_idx on public.system_integrators (user_id);

-- Meetings, calls and mails with an SI, newest first in the app.
create table if not exists public.si_meetings (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    si_id uuid not null references public.system_integrators (id) on delete cascade,
    met_on date not null default current_date,
    kind text not null default 'Meeting' check (kind in ('Meeting', 'Call', 'Email', 'WhatsApp', 'Other')),
    notes text not null default '',
    created_at timestamptz not null default now()
);
create index if not exists si_meetings_user_idx on public.si_meetings (user_id);
create index if not exists si_meetings_si_idx on public.si_meetings (si_id);

alter table public.system_integrators enable row level security;
alter table public.si_meetings enable row level security;
drop policy if exists "own system integrators" on public.system_integrators;
create policy "own system integrators" on public.system_integrators for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
drop policy if exists "own si meetings" on public.si_meetings;
create policy "own si meetings" on public.si_meetings for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
