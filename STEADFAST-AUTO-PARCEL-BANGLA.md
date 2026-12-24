# XOVA Steadfast Auto Parcel — Setup (Bangla)

## What this adds
- Admin-only server endpoint: `POST /api/steadfast-booking`
- Barcode value format: `XOVA-<order UUID>`
- Invoice displays a Code 128 barcode.
- Admin can scan the barcode into the Steadfast Auto Parcel field.
- Server reads the order from Supabase using the signed-in admin session, sends the COD parcel to Steadfast, then stores the consignment ID and tracking code.
- Repeated scans of an already-booked order return its existing tracking details.

## Required Vercel environment variables
The server reads these only at runtime:
- `STEADFAST_API_KEY`
- `STEADFAST_SECRET_KEY`

Never add either credential to browser JavaScript or commit them to GitHub.

## Required Supabase migration
Run `supabase/migrations/014_steadfast_parcel_booking.sql` once in the Supabase SQL Editor. It adds the Steadfast status, consignment, tracking, booking-time and error fields to `public.orders`.

## Deploy and verify
1. Wait for the Vercel deployment triggered by the GitHub commit to finish successfully.
2. Run migration 014 in Supabase SQL Editor.
3. Sign in to XOVA Admin.
4. Open a test order's View Invoice and scan its Code 128 barcode into the Steadfast Auto Parcel field.
5. Confirm the Consignment ID and Tracking Code appear in Admin and in the order row.

**Important:** Steadfast booking creates a real courier consignment. Do not scan a real customer order until you are ready to book it. If the API request times out with an unknown result, check the Steadfast merchant panel before retrying.
