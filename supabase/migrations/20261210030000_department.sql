-- Department on contacts, and the department of the contact chosen for each visit
alter table public.contacts add column if not exists department text not null default '';
alter table public.visits add column if not exists department text not null default '';
