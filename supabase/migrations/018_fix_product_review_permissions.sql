-- XOVA review permissions and product-linked review compatibility
alter table public.customer_reviews
  add column if not exists product_id uuid references public.products(id) on delete cascade;
alter table public.customer_reviews enable row level security;

drop policy if exists "Public can read approved XOVA reviews" on public.customer_reviews;
create policy "Public can read approved XOVA reviews"
  on public.customer_reviews for select to anon, authenticated
  using (is_approved = true);

drop policy if exists "XOVA admins can read all reviews" on public.customer_reviews;
create policy "XOVA admins can read all reviews"
  on public.customer_reviews for select to authenticated
  using (exists (
    select 1 from public.profiles p
    where p.id = auth.uid() and p.role = 'admin'
  ));

drop policy if exists "Customers can submit pending XOVA reviews" on public.customer_reviews;
drop policy if exists "XOVA admins can add reviews" on public.customer_reviews;
create policy "XOVA admins can add reviews"
  on public.customer_reviews for insert to authenticated
  with check (
    is_approved = false
    and exists (
      select 1 from public.profiles p
      where p.id = auth.uid() and p.role = 'admin'
    )
  );

drop policy if exists "XOVA admins can moderate reviews" on public.customer_reviews;
create policy "XOVA admins can moderate reviews"
  on public.customer_reviews for update to authenticated
  using (exists (
    select 1 from public.profiles p
    where p.id = auth.uid() and p.role = 'admin'
  ))
  with check (exists (
    select 1 from public.profiles p
    where p.id = auth.uid() and p.role = 'admin'
  ));

drop policy if exists "XOVA admins can delete reviews" on public.customer_reviews;
create policy "XOVA admins can delete reviews"
  on public.customer_reviews for delete to authenticated
  using (exists (
    select 1 from public.profiles p
    where p.id = auth.uid() and p.role = 'admin'
  ));

grant select on public.customer_reviews to anon, authenticated;
grant insert, update, delete on public.customer_reviews to authenticated;
