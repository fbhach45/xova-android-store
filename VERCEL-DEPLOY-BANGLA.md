# XOVA Collection Website — Vercel Deployment

The customer storefront is the root `index.html`. It uses the existing XOVA Supabase project and the same phone/password email-alias convention used by the current admin panel.

## Deploy to Vercel

1. Open https://vercel.com and sign in with the account connected to GitHub.
2. Choose **Add New → Project** and import `fbhach45/xova-android-store`.
3. Keep **Root Directory** as `./` (repository root).
4. Framework Preset: **Other**.
5. Leave Build Command and Output Directory empty/default. Vercel serves the static `index.html`.
6. Click **Deploy**. Later GitHub commits will trigger automatic deployments.

The existing admin page remains at `/admin/`.

## Supabase configuration checklist

- The browser uses the project's Supabase publishable/anon key. This key is intended for public clients; database access must be protected by Row Level Security. Never put a `service_role` key in browser code.
- In Supabase Authentication → URL Configuration, add the deployed Vercel URL to **Site URL** and **Redirect URLs** (also add the local preview URL if needed).
- Confirm the existing XOVA migrations have been applied, especially migrations 001–010, the `xova-product-images` public bucket exists, and the first admin profile has `role = 'admin'`.
- Keep customer/admin RLS policies enabled. Do not make orders, profiles, or admin writes public.

## Website features in this first web release

- Responsive luxury black + emerald storefront
- Product catalogue from Supabase, category filters and search
- Product discounts, cart and browser-persisted wishlist
- Customer phone/password account creation and sign-in
- Supabase COD checkout through `place_xova_order`
- Dhaka delivery ৳60 / outside Dhaka ৳120
- Existing admin dashboard at `/admin/`

## Important

The website and existing Android app read from the same Supabase database. Products, inventory, offers and orders therefore use shared backend records. The customer website is a first connected release; test sign-up, login, stock, checkout and admin order updates with a test account before sharing the public URL. Supabase email-confirmation settings can affect whether a newly registered account receives an immediate session.
