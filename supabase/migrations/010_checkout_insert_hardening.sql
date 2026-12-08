-- XOVA migration 010: force all customer orders through the trusted checkout RPC.
-- Direct table inserts allowed customers to submit arbitrary order totals/items.
-- place_xova_order is SECURITY DEFINER and performs server-side price, discount,
-- stock and delivery-charge validation, so customers do not need direct INSERT.

drop policy if exists "customer create own order" on public.orders;
drop policy if exists "customer add own order items" on public.order_items;

revoke insert on table public.orders from authenticated;
revoke insert on table public.order_items from authenticated;
