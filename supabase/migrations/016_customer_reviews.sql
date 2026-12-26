-- XOVA customer reviews with admin moderation
create table if not exists public.customer_reviews (
  id uuid primary key default gen_random_uuid(),
  customer_name text not null check (char_length(trim(customer_name)) between 2 and 70),
  rating smallint not null check (rating between 1 and 5),
  review_text text not null check (char_length(trim(review_text)) between 3 and 700),
  is_approved boolean not null default false,
  created_at timestamptz not null default now()
);
alter table public.customer_reviews enable row level security;
drop policy if exists "Public can read approved XOVA reviews" on public.customer_reviews;
create policy "Public can read approved XOVA reviews" on public.customer_reviews for select to anon, authenticated using (is_approved = true);
drop policy if exists "Customers can submit pending XOVA reviews" on public.customer_reviews;
create policy "Customers can submit pending XOVA reviews" on public.customer_reviews for insert to anon, authenticated with check (is_approved = false);
drop policy if exists "XOVA admins can read all reviews" on public.customer_reviews;
create policy "XOVA admins can read all reviews" on public.customer_reviews for select to authenticated using (exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin'));
drop policy if exists "XOVA admins can moderate reviews" on public.customer_reviews;
create policy "XOVA admins can moderate reviews" on public.customer_reviews for update to authenticated using (exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')) with check (exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin'));
drop policy if exists "XOVA admins can delete reviews" on public.customer_reviews;
create policy "XOVA admins can delete reviews" on public.customer_reviews for delete to authenticated using (exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin'));
grant select, insert on public.customer_reviews to anon, authenticated;
grant update, delete on public.customer_reviews to authenticated;
