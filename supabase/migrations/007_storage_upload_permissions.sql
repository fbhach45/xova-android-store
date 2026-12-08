-- XOVA migration 007: explicit Storage API privileges and admin-only writes.
-- Run after migrations 001-006. RLS remains enabled; these grants do not make
-- product images writable by customers because the policies below require admin role.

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
