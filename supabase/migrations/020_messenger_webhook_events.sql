-- XOVA migration 020: private storage for signed Meta Page webhook deliveries.
-- Only server-side service-role code may access this table. Never expose service_role to browsers.
create table if not exists public.messenger_webhook_events (
  id bigint generated always as identity primary key,
  event_key text not null unique,
  object_type text not null check (object_type = 'page'),
  page_id text not null,
  payload jsonb not null,
  received_at timestamptz not null default now(),
  processed_at timestamptz,
  processing_error text
);

create index if not exists messenger_webhook_events_received_idx
  on public.messenger_webhook_events(received_at desc);
create index if not exists messenger_webhook_events_page_idx
  on public.messenger_webhook_events(page_id, received_at desc);

alter table public.messenger_webhook_events enable row level security;
revoke all on public.messenger_webhook_events from anon, authenticated, public;
-- Supabase service_role bypasses RLS and is used only by Vercel server functions.
