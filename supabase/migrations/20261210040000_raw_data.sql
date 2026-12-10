-- Fields needed to create a Vtiger Raw Data record for a company that has no CRM account yet.
alter table public.companies add column if not exists website text not null default '';
alter table public.companies add column if not exists ownership text not null default '';
alter table public.companies add column if not exists city text not null default '';
alter table public.companies add column if not exists pincode text not null default '';
-- '' = nothing sent, 'Sent' = Raw Data created in CRM and waiting for approval, 'Approved' = account exists
alter table public.companies add column if not exists raw_data_status text not null default '';
alter table public.companies add column if not exists raw_data_no text not null default '';
