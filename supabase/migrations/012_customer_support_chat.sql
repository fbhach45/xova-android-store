-- XOVA migration 012: secure customer support chat between website customers and admins.
create table if not exists public.support_chat_messages (
  id bigint generated always as identity primary key,
  customer_id uuid not null references auth.users(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  sender_role text not null check (sender_role in ('customer','admin')),
  message text not null check (char_length(message) between 1 and 1500),
  created_at timestamptz not null default now()
);
create index if not exists support_chat_customer_created_idx
  on public.support_chat_messages(customer_id, created_at);

alter table public.support_chat_messages enable row level security;
revoke all on public.support_chat_messages from anon, public;
grant select, insert on public.support_chat_messages to authenticated;
grant usage, select on sequence public.support_chat_messages_id_seq to authenticated;

drop policy if exists "support chat read own or admin" on public.support_chat_messages;
create policy "support chat read own or admin"
on public.support_chat_messages for select to authenticated
using (
  customer_id = auth.uid()
  or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
);

drop policy if exists "support chat customer or admin send" on public.support_chat_messages;
create policy "support chat customer or admin send"
on public.support_chat_messages for insert to authenticated
with check (
  (sender_role = 'customer' and customer_id = auth.uid() and sender_id = auth.uid())
  or
  (sender_role = 'admin' and sender_id = auth.uid()
    and exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin'))
);

do $$
begin
  alter publication supabase_realtime add table public.support_chat_messages;
exception when duplicate_object then
  null;
when undefined_object then
  raise notice 'supabase_realtime publication not found; enable Realtime for support_chat_messages in Supabase Dashboard.';
end $$;
