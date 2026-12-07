# XOVA Android Jewellery App — প্রাথমিক Source Code

এই ZIP-এ XOVA Android অ্যাপের Kotlin + Jetpack Compose prototype এবং GitHub Actions cloud APK build workflow আছে।

## এখন কী কাজ করছে
- Black + Green XOVA UI
- Demo jewellery product list
- Product details
- Cart
- Cash on Delivery checkout form (এখন demo)
- Customer/Admin login screen (এখন demo UI)
- Admin dashboard prototype
- GitHub Actions দিয়ে cloud-এ Debug APK build করার workflow

## গুরুত্বপূর্ণ সীমাবদ্ধতা
এটি প্রথম UI prototype, production-ready দোকান নয়। Login এখনো আসল authentication নয়; checkout এখনো Supabase-এ order save করে না; Admin product/order management এখনো database-এর সঙ্গে যুক্ত নয়; product images এখন placeholder icons। বাস্তব কাস্টমার ব্যবহারের আগে Supabase Auth, database, Row Level Security, image storage এবং order API সংযুক্ত করতে হবে। কোনো real password বা customer data এই demo build-এ ব্যবহার করবেন না।

## APK বানানোর ধাপ (কম্পিউটারে Android Studio লাগবে না)
1. GitHub account খুলুন/লগইন করুন: https://github.com
2. New repository তৈরি করুন, নাম দিন `xova-android-store`।
3. এই ZIP extract করে ভেতরের সব file/folder repository-তে upload করুন (ZIP ফাইলটিকে শুধু ZIP হিসেবে upload করবেন না)।
4. Commit changes করুন।
5. Repository-র **Actions** tab খুলুন। `Build XOVA Android APK` workflow চলবে।
6. সফল হলে workflow run খুলে **Artifacts** থেকে `XOVA-Android-APK` download করুন।
7. ZIP artifact extract করে `app-debug.apk` Android ফোনে পাঠিয়ে install করুন। ফোনে প্রয়োজন হলে browser/file manager থেকে app install permission দিন।

## পরের ধাপ
Supabase project তৈরি করে URL এবং anon/publishable key দিয়ে app-এ secure backend integration করতে হবে। `service_role` key কখনো Android app বা GitHub public repository-তে দেবেন না।
