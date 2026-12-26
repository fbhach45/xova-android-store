-- Allow website customers (including anonymous Supabase guest sessions) to submit product reviews.
-- All customer submissions remain pending until an admin approves them.
drop policy if exists "XOVA admins can add reviews" on public.customer_reviews;
drop policy if exists "Customers can submit pending XOVA reviews" on public.customer_reviews;

create policy "Customers can submit pending XOVA reviews"
  on public.customer_reviews
  for insert
  to authenticated
  with check (
    auth.uid() is not null
    and is_approved = false
    and product_id is not null
    and char_length(trim(customer_name)) between 2 and 80
    and rating between 1 and 5
    and char_length(trim(review_text)) between 3 and 2000
  );

grant select on public.customer_reviews to anon, authenticated;
grant insert on public.customer_reviews to authenticated;
