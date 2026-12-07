-- XOVA initial database schema
create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  full_name text not null default '',
  phone text unique,
  role text not null default 'customer' check (role in ('customer','admin')),
  created_at timestamptz not null default now()
);

create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  category text not null default 'Jewellery',
  description text not null default '',
  price numeric(12,2) not null default 0 check (price >= 0),
  stock integer not null default 0 check (stock >= 0),
  image_url text,
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.orders (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete restrict,
  customer_name text not null,
  phone text not null,
  address text not null,
  total numeric(12,2) not null check (total >= 0),
  payment_method text not null default 'COD' check (payment_method = 'COD'),
  status text not null default 'Pending'
    check (status in ('Pending','Confirmed','Processing','Shipped','Delivered','Cancelled','Returned')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.order_items (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  product_id uuid references public.products(id) on delete set null,
  product_name text not null,
  unit_price numeric(12,2) not null check (unit_price >= 0),
  quantity integer not null check (quantity > 0),
  line_total numeric(12,2) not null check (line_total >= 0)
);

create index if not exists products_active_idx on public.products(is_active);
create index if not exists orders_user_created_idx on public.orders(user_id, created_at desc);
create index if not exists order_items_order_idx on public.order_items(order_id);

create or replace function public.handle_new_xova_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id, full_name, phone)
  values (
    new.id,
    coalesce(new.raw_user_meta_data ->> 'full_name', ''),
    new.phone
  )
  on conflict (id) do update
    set full_name = excluded.full_name,
        phone = excluded.phone;
  return new;
end;
$$;

drop trigger if exists on_xova_auth_user_created on auth.users;
create trigger on_xova_auth_user_created
after insert or update of phone, raw_user_meta_data on auth.users
for each row execute procedure public.handle_new_xova_user();

create or replace function public.is_xova_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.profiles p
    where p.id = (select auth.uid()) and p.role = 'admin'
  );
$$;

alter table public.profiles enable row level security;
alter table public.products enable row level security;
alter table public.orders enable row level security;
alter table public.order_items enable row level security;

drop policy if exists "profile read self or admin" on public.profiles;
create policy "profile read self or admin" on public.profiles
for select to authenticated
using (id = (select auth.uid()) or public.is_xova_admin());

drop policy if exists "profile update self" on public.profiles;
create policy "profile update self" on public.profiles
for update to authenticated
using (id = (select auth.uid()) or public.is_xova_admin())
with check (
  (id = (select auth.uid()) and role = 'customer')
  or public.is_xova_admin()
);

drop policy if exists "active products public read" on public.products;
create policy "active products public read" on public.products
for select
using (is_active = true or public.is_xova_admin());

drop policy if exists "admin manage products" on public.products;
create policy "admin manage products" on public.products
for all to authenticated
using (public.is_xova_admin())
with check (public.is_xova_admin());

drop policy if exists "customer create own order" on public.orders;
create policy "customer create own order" on public.orders
for insert to authenticated
with check (user_id = (select auth.uid()));

drop policy if exists "customer read own or admin orders" on public.orders;
create policy "customer read own or admin orders" on public.orders
for select to authenticated
using (user_id = (select auth.uid()) or public.is_xova_admin());

drop policy if exists "admin update orders" on public.orders;
create policy "admin update orders" on public.orders
for update to authenticated
using (public.is_xova_admin())
with check (public.is_xova_admin());

drop policy if exists "customer add own order items" on public.order_items;
create policy "customer add own order items" on public.order_items
for insert to authenticated
with check (
  exists (
    select 1 from public.orders o
    where o.id = order_id and o.user_id = (select auth.uid())
  )
);

drop policy if exists "read own order items or admin" on public.order_items;
create policy "read own order items or admin" on public.order_items
for select to authenticated
using (
  public.is_xova_admin()
  or exists (
    select 1 from public.orders o
    where o.id = order_id and o.user_id = (select auth.uid())
  )
);

insert into storage.buckets (id, name, public)
values ('xova-product-images', 'xova-product-images', true)
on conflict (id) do update set public = true;

drop policy if exists "public view XOVA product images" on storage.objects;
create policy "public view XOVA product images" on storage.objects
for select using (bucket_id = 'xova-product-images');

drop policy if exists "admin upload XOVA product images" on storage.objects;
create policy "admin upload XOVA product images" on storage.objects
for insert to authenticated
with check (bucket_id = 'xova-product-images' and public.is_xova_admin());

drop policy if exists "admin update XOVA product images" on storage.objects;
create policy "admin update XOVA product images" on storage.objects
for update to authenticated
using (bucket_id = 'xova-product-images' and public.is_xova_admin())
with check (bucket_id = 'xova-product-images' and public.is_xova_admin());

drop policy if exists "admin delete XOVA product images" on storage.objects;
create policy "admin delete XOVA product images" on storage.objects
for delete to authenticated
using (bucket_id = 'xova-product-images' and public.is_xova_admin());

-- After creating your first customer account, promote your own phone number:
-- update public.profiles set role = 'admin' where phone = '+8801XXXXXXXXX';
