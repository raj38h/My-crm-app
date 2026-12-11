-- Company locations for the map, visit check-in times and next actions. All optional: nothing else reads them.

-- Where each company is (WGS84). Set by pasting a Google Maps link, "use my location", or by Claude from Google Maps.
alter table public.companies
  add column if not exists lat double precision,
  add column if not exists lng double precision;

-- Check-in / check-out: the times Raj taps the buttons on a visit (no location is kept).
-- The CRM run, Vtiger events and the day report never use these.
alter table public.visits
  add column if not exists checkin_at timestamptz,
  add column if not exists checkout_at timestamptz,
  -- next_action / next_date (yyyy-mm-dd) already exist; this marks the promise as done.
  add column if not exists next_done boolean not null default false;
