-- XOVA password-only mobile login support.
-- The Android app maps a normalized phone number to a private synthetic email
-- for Supabase Email/Password auth. No SMS or OTP is sent.
create or replace function public.handle_new_xova_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id, full_name, phone)
  values (
    new.id,
    coalesce(new.raw_user_meta_data ->> 'full_name', ''),
    coalesce(new.raw_user_meta_data ->> 'phone', new.phone)
  )
  on conflict (id) do update
    set full_name = excluded.full_name,
        phone = excluded.phone;
  return new;
end;
$$;
