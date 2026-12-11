-- The day Raw Data was filed in the CRM, so the app can show approvals (1-3 days) that run late.
alter table public.companies add column if not exists raw_data_sent_at timestamptz;

-- Companies already marked Sent have no date: count them from today.
update public.companies set raw_data_sent_at = now()
where lower(raw_data_status) = 'sent' and raw_data_sent_at is null;

-- Fills the date by itself when raw_data_status becomes 'Sent' (the CRM run sets the status), and clears it otherwise.
create or replace function public.set_raw_data_sent_at() returns trigger
language plpgsql set search_path = '' as $$
begin
    if lower(coalesce(new.raw_data_status, '')) <> 'sent' then
        new.raw_data_sent_at := null;
    elsif tg_op = 'INSERT' or new.raw_data_sent_at is null
        or (lower(coalesce(old.raw_data_status, '')) <> 'sent' and new.raw_data_sent_at is not distinct from old.raw_data_sent_at) then
        new.raw_data_sent_at := coalesce(case when tg_op = 'INSERT' then new.raw_data_sent_at end, now());
    end if;
    return new;
end $$;

drop trigger if exists companies_raw_data_sent_at on public.companies;
create trigger companies_raw_data_sent_at
    before insert or update of raw_data_status, raw_data_sent_at on public.companies
    for each row execute function public.set_raw_data_sent_at();
