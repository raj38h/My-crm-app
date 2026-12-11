-- Raj's own tracking in the app: competitors, deals, quotes and site photos.
-- None of this goes to Vtiger, the CRM run, Raw Data, events or the Excel exports.

-- What each account uses today, per Matrix product line (free text, e.g. "Hikvision NVRs").
alter table public.companies
  add column if not exists comp_cameras text not null default '',
  add column if not exists comp_telecom text not null default '',
  add column if not exists comp_access text not null default '';

-- Opportunities ("deals"): a product a client is interested in, rough value, stage.
create table if not exists public.opportunities (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    company_id uuid not null references public.companies (id) on delete cascade,
    category text not null default '' check (category in ('', 'Cameras', 'Telecom', 'Access control', 'Other')),
    product text not null default '',
    value numeric,
    stage text not null default 'Interested' check (stage in ('Interested', 'Demo', 'Quote', 'Won', 'Lost')),
    expected_close date,
    notes text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
create index if not exists opportunities_user_idx on public.opportunities (user_id);
create index if not exists opportunities_company_idx on public.opportunities (company_id);

-- Quotations sent. source/source_key/needs_review let a later read-only mail check add quotes without duplicates.
create table if not exists public.quotes (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    company_id uuid references public.companies (id) on delete set null,
    company_name text not null default '',
    opportunity_id uuid references public.opportunities (id) on delete set null,
    quote_date date not null default current_date,
    quote_no text not null default '',
    products text not null default '',
    value numeric,
    status text not null default 'Sent' check (status in ('Sent', 'Revised', 'Won', 'Lost')),
    follow_up date,
    notes text not null default '',
    source text not null default 'manual' check (source in ('manual', 'email')),
    source_key text,
    needs_review boolean not null default false,
    created_at timestamptz not null default now(),
    unique (user_id, source_key)
);
create index if not exists quotes_user_idx on public.quotes (user_id);
create index if not exists quotes_company_idx on public.quotes (company_id);

-- Site photos on a visit. The files are in the private "visit-photos" bucket under <user id>/<visit id>/.
create table if not exists public.visit_photos (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    visit_id uuid not null references public.visits (id) on delete cascade,
    company_id uuid references public.companies (id) on delete set null,
    path text not null,
    created_at timestamptz not null default now()
);
create index if not exists visit_photos_visit_idx on public.visit_photos (visit_id);
create index if not exists visit_photos_company_idx on public.visit_photos (company_id);

alter table public.opportunities enable row level security;
alter table public.quotes enable row level security;
alter table public.visit_photos enable row level security;
drop policy if exists "own opportunities" on public.opportunities;
create policy "own opportunities" on public.opportunities for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
drop policy if exists "own quotes" on public.quotes;
create policy "own quotes" on public.quotes for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
drop policy if exists "own visit photos" on public.visit_photos;
create policy "own visit photos" on public.visit_photos for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

-- Private bucket, 5 MB per file, JPEG only. Each user reads and writes only their own folder.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('visit-photos', 'visit-photos', false, 5242880, array['image/jpeg'])
on conflict (id) do update set public = false, file_size_limit = 5242880, allowed_mime_types = array['image/jpeg'];

drop policy if exists "own visit photo files" on storage.objects;
create policy "own visit photo files" on storage.objects for all to authenticated
    using (bucket_id = 'visit-photos' and (storage.foldername(name))[1] = (select auth.uid())::text)
    with check (bucket_id = 'visit-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
