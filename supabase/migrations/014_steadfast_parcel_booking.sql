-- XOVA migration 014: Steadfast parcel booking fields.
-- Run in Supabase SQL Editor after migration 013.

alter table public.orders
  add column if not exists steadfast_status text,
  add column if not exists steadfast_consignment_id bigint,
  add column if not exists steadfast_tracking_code text,
  add column if not exists steadfast_booked_at timestamptz,
  add column if not exists steadfast_error text;

create unique index if not exists orders_steadfast_consignment_id_uidx
  on public.orders(steadfast_consignment_id)
  where steadfast_consignment_id is not null;

create index if not exists orders_steadfast_status_idx
  on public.orders(steadfast_status);
