-- Link to the rep's Claude project chat, opened by the Assistant's "Sync CRM now" button.
-- Kept in the database (not the public repo). Set it in the SQL editor.
alter table public.profile add column if not exists claude_url text not null default '';
