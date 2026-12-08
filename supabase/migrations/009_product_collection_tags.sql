-- XOVA homepage product collections.
-- Run once in Supabase SQL Editor after migrations 001-008.
alter table public.products
  add column if not exists collection_tags text[] not null default '{}'::text[];

create index if not exists products_collection_tags_gin_idx
  on public.products using gin (collection_tags);
