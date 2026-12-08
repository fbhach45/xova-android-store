-- XOVA migration 008: custom product categories and genuine product discounts.
-- Run after migrations 001-007 in Supabase SQL Editor.

alter table public.products
  add column if not exists discount_percent integer not null default 0
  check (discount_percent >= 0 and discount_percent <= 50);

-- Persisted custom categories are stored in app_settings.product_categories as a JSON array.
insert into public.app_settings(key, value, updated_at)
values ('product_categories', '["Necklace","Bracelet","Earrings","Ring"]', now())
on conflict (key) do nothing;

-- Rebuild COD checkout so discounts are verified and calculated by the database,
-- not trusted from the customer's device.
drop function if exists public.place_xova_order(text, text, text, jsonb, integer);

create or replace function public.place_xova_order(
  p_customer_name text,
  p_phone text,
  p_address text,
  p_items jsonb,
  p_delivery_charge integer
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
  v_sale_price numeric(12,2);
  v_subtotal numeric(12,2) := 0;
  v_delivery_charge integer := coalesce(p_delivery_charge, -1);
begin
  if v_user_id is null then
    raise exception 'Please login before placing an order';
  end if;
  if coalesce(trim(p_customer_name), '') = '' or
     coalesce(trim(p_phone), '') = '' or
     coalesce(trim(p_address), '') = '' then
    raise exception 'Name, phone and delivery address are required';
  end if;
  if v_delivery_charge not in (60, 120) then
    raise exception 'Invalid delivery charge. Choose Inside Dhaka (60) or Outside Dhaka (120).';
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
    v_sale_price := round(v_product.price * (100 - v_product.discount_percent) / 100.0, 2);
    v_subtotal := v_subtotal + (v_sale_price * v_qty);
  end loop;

  insert into public.orders(user_id, customer_name, phone, address, total, delivery_charge, payment_method)
  values (
    v_user_id, trim(p_customer_name), trim(p_phone), trim(p_address),
    v_subtotal + v_delivery_charge, v_delivery_charge, 'COD'
  )
  returning id into v_order_id;

  for v_item in select value from jsonb_array_elements(p_items)
  loop
    v_qty := (v_item ->> 'quantity')::integer;
    select * into v_product
      from public.products
      where id = (v_item ->> 'product_id')::uuid
        and is_active = true
      for update;
    v_sale_price := round(v_product.price * (100 - v_product.discount_percent) / 100.0, 2);
    insert into public.order_items(order_id, product_id, product_name, unit_price, quantity, line_total)
    values (v_order_id, v_product.id, v_product.name, v_sale_price, v_qty, v_sale_price * v_qty);
    update public.products set stock = stock - v_qty, updated_at = now()
      where id = v_product.id;
  end loop;
  return v_order_id;
end;
$$;

revoke all on function public.place_xova_order(text,text,text,jsonb,integer) from public;
grant execute on function public.place_xova_order(text,text,text,jsonb,integer) to authenticated;
