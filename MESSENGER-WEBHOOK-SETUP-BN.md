# XOVA Messenger Webhook — প্রথম ধাপ

এই পরিবর্তনটি শুধু নিরাপদ Meta webhook receiver ও private event storage যোগ করে। Customer website, Android app, order flow বা বর্তমান Admin UI পরিবর্তন করে না।

## 1. Supabase migration
Supabase SQL Editor-এ `supabase/migrations/020_messenger_webhook_events.sql` ফাইলের SQL একবার চালাতে হবে। Table-এ browser access বন্ধ; শুধু server-side service role ব্যবহার করবে।

## 2. Vercel Environment Variables
Vercel Project → Settings → Environment Variables-এ নিচের মানগুলো যোগ করুন (Production, Preview—যে environment-এ পরীক্ষা করবেন সেখানে):

- `META_APP_SECRET` — Meta Developer App-এর App Secret
- `META_VERIFY_TOKEN` — আপনার নিজের তৈরি করা দীর্ঘ random secret; Meta callback verification-এ একই মান দিতে হবে
- `META_PAGE_ID` — XOVA Facebook Page ID
- `META_PAGE_ACCESS_TOKEN` — পরবর্তী send/subscribe ধাপের জন্য; এই webhook receiver এখনো এটি ব্যবহার করে না
- `SUPABASE_SERVICE_ROLE_KEY` — XOVA Supabase-এর server-only Secret key (`sb_secret_...`); legacy `service_role` JWT-ও গ্রহণযোগ্য। নতুন `sb_secret_...` key শুধু `apikey` header-এ পাঠানো হয়।
- `SUPABASE_URL` — `https://lgncfjgqvztwzuytwsic.supabase.co`

কোনো Secret GitHub-এ, frontend HTML-এ বা ChatGPT-তে দেবেন না। `sb_publishable_...`/anon key এখানে ব্যবহার করবেন না। `sb_secret_...` key কখনো `Authorization: Bearer` হিসেবে পাঠাবেন না; webhook code এটি শুধু `apikey` header-এ পাঠায়।

## 3. Meta Webhooks
Deployment-এর পর Callback URL হবে:
`https://xova-collection.vercel.app/api/messenger-webhook`

Verify Token হবে Vercel-এ সেট করা `META_VERIFY_TOKEN`-এর হুবহু একই মান। প্রথমে শুধু Page object-এর messages event subscribe করে নিজের Page/admin test account দিয়ে পরীক্ষা করুন। App Review বা production customer messaging চালুর আগে Meta permission ও messaging policy eligibility যাচাই করতে হবে।

## বর্তমান সীমাবদ্ধতা
- এই ধাপে webhook-এর signed delivery Supabase-এ জমা হবে; Admin Panel inbox বা send-campaign UI এখনো যোগ হয়নি।
- কোনো promotional message স্বয়ংক্রিয়ভাবে পাঠানো হবে না।
- Page-এ customer নিজে message না করলে order phone number থেকে Messenger recipient/PSID বের করা যায় না।
- Meta retry করতে পারে; duplicate webhook delivery event_key দিয়ে বাদ দেওয়া হয়।
