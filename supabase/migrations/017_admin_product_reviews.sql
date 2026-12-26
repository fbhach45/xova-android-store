-- XOVA product-linked, admin-managed customer reviews
alter table public.customer_reviews
  add column if not exists product_id uuid references public.products(id) on delete cascade;

drop policy if exists "Customers can submit pending XOVA reviews" on public.customer_reviews;
drop policy if exists "XOVA admins can add reviews" on public.customer_reviews;
create policy "XOVA admins can add reviews" on public.customer_reviews
  for insert to authenticated
  with check (
    is_approved = false
    and exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );

grant select on public.customer_reviews to anon, authenticated;
grant insert, update, delete on public.customer_reviews to authenticated;
