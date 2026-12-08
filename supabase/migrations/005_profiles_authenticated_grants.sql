-- XOVA migration 005: grant table privileges required by profile RLS policies.
-- RLS controls which rows/columns can be accessed; SQL GRANT is also required.
grant select, update on table public.profiles to authenticated;
