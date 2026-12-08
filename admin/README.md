# XOVA Desktop Admin

This folder contains the computer/browser admin dashboard for the XOVA Android jewellery store.

## Deploy free with Netlify

1. Sign in to Netlify and choose **Add new site → Import an existing project**.
2. Connect the GitHub repository `fbhach45/xova-android-store`.
3. Select the `main` branch.
4. Netlify reads the root `netlify.toml` automatically. The publish directory is `admin`; no build command is required.
5. Deploy the site and open the generated Netlify URL on a computer.

## Admin security

- The page signs in with the registered XOVA mobile number and password.
- After sign-in, it checks `profiles.role` and signs out any account that is not `admin`.
- Never place a Supabase `service_role` key in this page. It uses only the public publishable key; Row Level Security remains responsible for protecting data and Storage.
- Do not enable public admin registration. Promote the owner's existing profile to `admin` through Supabase SQL only.

## Included controls

- Product create, edit, delete and product-photo upload.
- Order list, delivery-charge display and status updates.
- Customer list.
- Total, today, monthly and delivered sales metrics.
- App logo and three home-banner upload/settings (synchronized with the Android auto-slider).

The dashboard requires the existing Supabase schema and Storage bucket `xova-product-images`.
