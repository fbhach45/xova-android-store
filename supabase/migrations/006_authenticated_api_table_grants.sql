-- XOVA migration 006: explicit API privileges for tables protected by RLS.
-- Run after migrations 001-005. These GRANTs do not bypass RLS:
-- customers can only access rows allowed by the policies in migration 001/002.

grant select on table public.products to anon, authenticated;
grant insert, update, delete on table public.products to authenticated;

grant select, insert, update on table public.orders to authenticated;
grant select, insert on table public.order_items to authenticated;

grant select on table public.app_settings to anon, authenticated;
grant insert, update, delete on table public.app_settings to authenticated;

-- Keep the admin predicate callable by authenticated sessions used by policies.
grant execute on function public.is_xova_admin() to authenticated;
