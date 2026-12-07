-- XOVA secure checkout and admin helpers (run after 001_xova_schema.sql)
create or replace function public.place_xova_order(
  p_customer_name text,
  p_phone text,
  p_address text,
  p_items jsonb
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_order_id uuid;
  v_item jsonb;
  v_product public.products%rowtype;
  v_qty integer;
  v_total numeric(12,2) := 0;
begin
  if v_user_id is null then
    raise exception 'Please login before placing an order';
  end if;
  if coalesce(trim(p_customer_name), '') = '' or
     coalesce(trim(p_phone), '') = '' or
     coalesce(trim(p_address), '') = '' then
    raise exception 'Name, phone and delivery address are required';
  end if;
  if jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
    raise exception 'Your cart is empty';
  end if;

  for v_item in select value from jsonb_array_elements(p_items)
  loop
    v_qty := greatest(0, coalesce((v_item ->> 'quantity')::integer, 0));
    if v_qty < 1 then raise exception 'Invalid product quantity'; end if;
    select * into v_product
      from public.products
      where id = (v_item ->> 'product_id')::uuid
        and is_active = true
      for update;
    if not found then raise exception 'A product is unavailable'; end if;
    if v_product.stock < v_qty then
      raise exception 'Insufficient stock for %', v_product.name;
    end if;
    v_total := v_total + (v_product.price * v_qty);
  end loop;

  insert into public.orders(user_id, customer_name, phone, address, total, payment_method)
  values (v_user_id, trim(p_customer_name), trim(p_phone), trim(p_address), v_total, 'COD')
  returning id into v_order_id;

  for v_item in select value from jsonb_array_elements(p_items)
  loop
    v_qty := (v_item ->> 'quantity')::integer;
    select * into v_product
      from public.products
      where id = (v_item ->> 'product_id')::uuid
        and is_active = true
      for update;
    insert into public.order_items(order_id, product_id, product_name, unit_price, quantity, line_total)
    values (v_order_id, v_product.id, v_product.name, v_product.price, v_qty, v_product.price * v_qty);
    update public.products set stock = stock - v_qty, updated_at = now()
      where id = v_product.id;
  end loop;
  return v_order_id;
end;
$$;

revoke all on function public.place_xova_order(text,text,text,jsonb) from public;
grant execute on function public.place_xova_order(text,text,text,jsonb) to authenticated;

create table if not exists public.app_settings (
  key text primary key,
  value text not null default '',
  updated_at timestamptz not null default now()
);
alter table public.app_settings enable row level security;
drop policy if exists "public read app settings" on public.app_settings;
create policy "public read app settings" on public.app_settings
for select using (true);
drop policy if exists "admin manage app settings" on public.app_settings;
create policy "admin manage app settings" on public.app_settings
for all to authenticated
using (public.is_xova_admin())
with check (public.is_xova_admin());

insert into storage.buckets(id, name, public)
values ('xova-product-images','xova-product-images',true)
on conflict (id) do update set public = true;
