-- Evening daily report fields on each visit
alter table public.visits
  add column if not exists status text not null default '',
  add column if not exists feedback text not null default '',
  add column if not exists next_action text not null default '',
  add column if not exists next_date text not null default '',
  add column if not exists contact_phone text not null default '',
  add column if not exists contact_email text not null default '';
