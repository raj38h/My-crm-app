-- Email templates the rep writes (Introduction, Follow-up ...) and sends to customers from Gmail after a visit.
create table if not exists public.email_templates (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    name text not null,
    subject text not null default '',
    body text not null default '',
    created_at timestamptz not null default now()
);
create index if not exists email_templates_user_id_idx on public.email_templates (user_id);
alter table public.email_templates enable row level security;
drop policy if exists "own email templates" on public.email_templates;
create policy "own email templates" on public.email_templates for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
