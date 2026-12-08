-- XOVA migration 007: complete authenticated API and Storage grants.
-- Safe to run after 001-006. Repeating GRANTs is harmless.
-- RLS policies remain enabled and continue to restrict writes to admins.

grant select, update on table public.profiles to authenticated;
grant select on table public.products to anon, authenticated;
grant insert, update, delete on table public.products to authenticated;
grant select, insert, update on table public.orders to authenticated;
grant select, insert on table public.order_items to authenticated;
grant select on table public.app_settings to anon, authenticated;
grant insert, update, delete on table public.app_settings to authenticated;
grant execute on function public.is_xova_admin() to authenticated;

grant usage on schema storage to authenticated;
grant select, insert, update, delete on table storage.objects to authenticated;

drop policy if exists "public view XOVA product images" on storage.objects;
create policy "public view XOVA product images"
on storage.objects for select
using (bucket_id = 'xova-product-images');

drop policy if exists "admin upload XOVA product images" on storage.objects;
create policy "admin upload XOVA product images"
on storage.objects for insert to authenticated
with check (bucket_id = 'xova-product-images' and public.is_xova_admin());

drop policy if exists "admin update XOVA product images" on storage.objects;
create policy "admin update XOVA product images"
on storage.objects for update to authenticated
using (bucket_id = 'xova-product-images' and public.is_xova_admin())
with check (bucket_id = 'xova-product-images' and public.is_xova_admin());

drop policy if exists "admin delete XOVA product images" on storage.objects;
create policy "admin delete XOVA product images"
on storage.objects for delete to authenticated
using (bucket_id = 'xova-product-images' and public.is_xova_admin());

update storage.buckets
set public = true,
    file_size_limit = 8388608,
    allowed_mime_types = array['image/jpeg','image/png','image/webp','image/gif']
where id = 'xova-product-images';
